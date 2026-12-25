package ai.mcbi.answers;

import ai.mcbi.config.ConfigState;
import ai.mcbi.journal.Place;
import ai.mcbi.journal.WorldFinder;
import ai.mcbi.port.GameCalls;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.stream.StreamSupport;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;

// Follows the items the player's deaths dropped in a single-player world, until they are picked up
// or gone. A server does not tell the client which items those are.
public final class DroppedItems {
  // ItemEntity.LIFETIME, which is private: the age in ticks at which the game removes an item.
  private static final int LIFETIME_TICKS = 6000;

  // Set by the game.
  private static final int TICKS_PER_SECOND = 20;

  // How far ItemEntity.mergeWithNeighbours looks, along the ground.
  private static final double MERGE_RANGE = 0.5;

  // How far from a player's body Player.aiStep picks items up.
  private static final double PICKUP_RANGE = 1;
  private static final double PICKUP_RANGE_UP_AND_DOWN = 0.5;

  // The requirement's: a paused timer hides after 5 minutes of one look a second, and at most 3
  // show.
  private static final int PAUSED_LOOKS_SHOWN = 5 * 60;
  private static final int TIMERS_SHOWN = 3;

  private final ConfigState config;
  // Written on the client thread, read on the server's.
  private volatile boolean isJournalEnabled;

  // Everything below is read and written on the integrated server's thread only.
  // Newest first. The latest stays when its items are gone, the others do not.
  private final List<FollowedDeath> deaths = new ArrayList<>();
  // Whether the saved deaths of the open world are among them. The game can save a world while it
  // opens, before SERVER_STARTED.
  private boolean hasLoaded;
  // The items of a death that is happening, which the game can still call off.
  private final Map<UUID, DroppedItem> dropping = new HashMap<>();
  // The tick in which the player is dying. The game drops everything before that tick's
  // AFTER_DEATH.
  private Optional<Integer> dyingTick = Optional.empty();
  // The tick in which the game removes the dead player. Only then does it drop what was on the
  // cursor and in a crafting grid.
  private Optional<Integer> removedTick = Optional.empty();

  public DroppedItems(ConfigState config) {
    this.config = config;
    this.isJournalEnabled = config.current().isJournalEnabled();
  }

  public void register() {
    config.listen(changed -> isJournalEnabled = changed.isJournalEnabled());
    ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
      if (isOwner(entity)) {
        dropping.clear();
        dyingTick = Optional.of(entity.level().getServer().getTickCount());
      }
      return true;
    });
    ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> died(entity));
    ServerEntityEvents.ENTITY_LOAD.register(this::loaded);
    ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> unloaded(entity));
    ServerLifecycleEvents.SERVER_STARTED.register(this::load);
    // With the world itself, so that the file and the items on the ground agree.
    ServerLifecycleEvents.AFTER_SAVE.register((server, isFlushed, isForced) -> save(server));
    ServerLifecycleEvents.SERVER_STOPPED.register(server -> forget());
  }

  // Empty on a server, and when no death dropped anything that is known. Client thread only.
  public CompletableFuture<Optional<DroppedAt>> latest() {
    return ask(Optional.empty(), this::lookAtLatest);
  }

  // Those to show, newest first. Called once a second. Client thread only.
  public CompletableFuture<List<ItemsTimer>> timers() {
    return ask(List.of(), this::lookAtAll);
  }

  private static <T> CompletableFuture<T> ask(T onServer, Function<MinecraftServer, T> look) {
    final IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
    if (server == null) {
      return CompletableFuture.completedFuture(onServer);
    }
    final var reply = new CompletableFuture<T>();
    server.execute(() -> reply.complete(look.apply(server)));
    return reply;
  }

  private Optional<DroppedAt> lookAtLatest(MinecraftServer server) {
    if (deaths.isEmpty() || !deaths.getFirst().hasDropped) {
      return Optional.empty();
    }
    final FollowedDeath latest = deaths.getFirst();
    final ItemsLeft left =
        look(server, latest).map(ItemsTimer::itemsLeft).orElseGet(ItemsLeft.Gone::new);
    return Optional.of(new DroppedAt(latest.place, left));
  }

  private List<ItemsTimer> lookAtAll(MinecraftServer server) {
    final List<ItemsTimer> shown = new ArrayList<>();
    for (FollowedDeath death : deaths) {
      final Optional<ItemsTimer> timer = look(server, death);
      if (timer.isEmpty()) {
        continue;
      }
      death.pausedLooks = timer.get().isCounting() ? 0 : death.pausedLooks + 1;
      if (death.pausedLooks <= PAUSED_LOOKS_SHOWN) {
        shown.add(timer.get());
      }
    }
    dropFinishedDeaths();
    return shown.stream().limit(TIMERS_SHOWN).toList();
  }

  private void dropFinishedDeaths() {
    deaths.removeIf(death -> death != deaths.getFirst() && death.items.isEmpty());
  }

  private void loaded(Entity entity, ServerLevel level) {
    if (!(entity instanceof ItemEntity item)) {
      return;
    }
    final Optional<Integer> tick = Optional.of(level.getServer().getTickCount());
    if (dyingTick.equals(tick)) {
      dropping.put(item.getUUID(), describe(item));
    } else if (removedTick.equals(tick) && !deaths.isEmpty()) {
      deaths.getFirst().items.put(item.getUUID(), describe(item));
      deaths.getFirst().hasDropped = true;
    }
  }

  // The game also unloads an item that still exists, with its chunk.
  private void unloaded(Entity entity) {
    if (entity instanceof LivingEntity living && living.isDeadOrDying() && isOwner(living)) {
      removedTick = Optional.of(living.level().getServer().getTickCount());
      return;
    }
    if (!(entity instanceof ItemEntity item)) {
      return;
    }
    for (FollowedDeath death : deaths) {
      if (death.items.containsKey(item.getUUID())) {
        unloaded(item, death);
      }
    }
  }

  private static void unloaded(ItemEntity item, FollowedDeath death) {
    final String itemId = death.items.get(item.getUUID()).itemId();
    if (item.getRemovalReason() == null || !item.getRemovalReason().shouldDestroy()) {
      death.items.put(item.getUUID(), new DroppedItem(itemId, place(item), item.getAge()));
      return;
    }
    death.items.remove(item.getUUID());
    findMerged(item, itemId)
        .forEach(merged -> death.items.putIfAbsent(merged.getUUID(), describe(merged)));
  }

  // The stacks lying nearby that can have taken the item in, as ItemEntity.merge does, which leaves
  // them no older than it. Empty when the item was not emptied, or a player was close enough to
  // pick it up.
  private static List<ItemEntity> findMerged(ItemEntity item, String itemId) {
    if (!item.getItem().isEmpty() || isInPickupRange(item)) {
      return List.of();
    }
    return item.level()
        .getEntitiesOfClass(
            ItemEntity.class,
            item.getBoundingBox().inflate(MERGE_RANGE, 0, MERGE_RANGE),
            other ->
                other != item
                    && other.isAlive()
                    && itemId(other).equals(itemId)
                    && other.getAge() <= item.getAge());
  }

  private static boolean isInPickupRange(ItemEntity item) {
    return !item.level()
        .getEntitiesOfClass(
            Player.class,
            item.getBoundingBox().inflate(PICKUP_RANGE, PICKUP_RANGE_UP_AND_DOWN, PICKUP_RANGE),
            Player::isAlive)
        .isEmpty();
  }

  private void died(LivingEntity entity) {
    if (!isOwner(entity)) {
      return;
    }
    deaths.addFirst(new FollowedDeath(place(entity), dropping));
    dropping.clear();
    dyingTick = Optional.empty();
    removedTick = Optional.empty();
    dropFinishedDeaths();
  }

  private void load(MinecraftServer server) {
    hasLoaded = true;
    for (DeathItems saved : DroppedItemsFile.load(WorldFinder.journalFolder(server))) {
      if (saved.items().values().stream().allMatch(item -> isInWorld(server, item))) {
        deaths.add(new FollowedDeath(saved.place(), saved.items()));
      }
    }
  }

  // The file can name a dimension of a mod that was removed since.
  private static boolean isInWorld(MinecraftServer server, DroppedItem item) {
    return level(server, item.place()).isPresent();
  }

  private void save(MinecraftServer server) {
    if (!isJournalEnabled || !hasLoaded) {
      return;
    }
    for (FollowedDeath death : deaths) {
      update(server, death);
    }
    DroppedItemsFile.save(
        WorldFinder.journalFolder(server),
        deaths.stream()
            .filter(death -> !death.items.isEmpty())
            .map(death -> new DeathItems(death.place, death.items))
            .toList());
  }

  private void forget() {
    hasLoaded = false;
    deaths.clear();
    dropping.clear();
    dyingTick = Optional.empty();
    removedTick = Optional.empty();
  }

  // Empty when all of its items are gone.
  private static Optional<ItemsTimer> look(MinecraftServer server, FollowedDeath death) {
    update(server, death);
    return death.items.values().stream()
        .map(item ->
            new ItemsTimer(timeLeft(item.ageTicks()), isCounting(server, item), item.place()))
        .min(
            Comparator.comparing((ItemsTimer timer) -> !timer.isCounting())
                .thenComparing(ItemsTimer::left));
  }

  private static void update(MinecraftServer server, FollowedDeath death) {
    death.items.entrySet().removeIf(known -> isGone(server, known.getKey(), known.getValue()));
    death.items.replaceAll((id, known) ->
        find(server, id)
            .map(item -> new DroppedItem(known.itemId(), place(item), item.getAge()))
            .orElse(known));
  }

  private static Optional<ItemEntity> find(MinecraftServer server, UUID id) {
    return server.overworld().getEntityInAnyDimension(id) instanceof ItemEntity item
        ? Optional.of(item)
        : Optional.empty();
  }

  // Whether the item is missing from a chunk that would hold it, as when the world was played
  // without the mod in between.
  private static boolean isGone(MinecraftServer server, UUID id, DroppedItem known) {
    final ServerLevel level = level(server, known.place()).orElseThrow();
    final BlockPos position = position(known.place());
    return level.isPositionEntityTicking(position)
        && GameCalls.areEntitiesLoaded(level, position)
        && find(server, id).isEmpty();
  }

  private static boolean isCounting(MinecraftServer server, DroppedItem item) {
    final ServerLevel level = level(server, item.place()).orElseThrow();
    final BlockPos position = position(item.place());
    return level.tickRateManager().runsNormally()
        && (level.isPositionEntityTicking(position)
            || isNearOwner(level, position, server.getPlayerList()));
  }

  // Whether the game runs the item's chunk for the player, as DistanceManager decides. Right after
  // a respawn it has not loaded the chunk again yet.
  private static boolean isNearOwner(ServerLevel level, BlockPos item, PlayerList players) {
    final int distance = Math.min(players.getViewDistance(), players.getSimulationDistance());
    return players.getPlayers().stream()
        .filter(DroppedItems::isOwner)
        .anyMatch(owner ->
            owner.level() == level
                && owner.chunkPosition().getChessboardDistance(GameCalls.chunkContaining(item))
                    <= distance);
  }

  private static Duration timeLeft(int ageTicks) {
    return Duration.ofSeconds((LIFETIME_TICKS - ageTicks) / TICKS_PER_SECOND);
  }

  // The player on this computer, not a LAN guest.
  private static boolean isOwner(LivingEntity entity) {
    return entity instanceof ServerPlayer player
        && player.level().getServer().isSingleplayerOwner(player.nameAndId());
  }

  private static DroppedItem describe(ItemEntity item) {
    return new DroppedItem(itemId(item), place(item), item.getAge());
  }

  private static String itemId(ItemEntity item) {
    return BuiltInRegistries.ITEM.getKey(item.getItem().getItem()).toString();
  }

  private static Place place(Entity entity) {
    final BlockPos position = entity.blockPosition();
    return new Place(
        entity.level().dimension().identifier().toString(),
        position.getX(),
        position.getY(),
        position.getZ());
  }

  private static BlockPos position(Place place) {
    return new BlockPos(place.x(), place.y(), place.z());
  }

  private static Optional<ServerLevel> level(MinecraftServer server, Place place) {
    return StreamSupport.stream(server.getAllLevels().spliterator(), false)
        .filter(level -> level.dimension().identifier().toString().equals(place.dimension()))
        .findFirst();
  }

  private static final class FollowedDeath {
    private final Place place;
    private final Map<UUID, DroppedItem> items;
    // Whether the death dropped anything, picked up since or not.
    private boolean hasDropped;
    // Since the timer last counted.
    private int pausedLooks;

    private FollowedDeath(Place place, Map<UUID, DroppedItem> items) {
      this.place = place;
      this.items = new HashMap<>(items);
      this.hasDropped = !items.isEmpty();
    }
  }
}
