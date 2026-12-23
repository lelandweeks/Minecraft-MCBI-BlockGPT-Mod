package ai.mcbi.answers;

import ai.mcbi.journal.Place;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

// Follows the items the player's latest death dropped in a single-player world. A server does not
// tell the client which items those are.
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

  // Everything below is read and written on the integrated server's thread only.
  // By the item entity's id.
  private final Map<UUID, Dropped> dropped = new HashMap<>();
  // The items of a death that is happening, which the game can still call off.
  private final Map<UUID, Dropped> dropping = new HashMap<>();
  private Optional<Place> diedAt = Optional.empty();
  // Whether that death dropped anything, picked up since or not.
  private boolean hasDropped;
  // The tick in which the player is dying. The game drops everything before that tick's
  // AFTER_DEATH.
  private Optional<Integer> dyingTick = Optional.empty();
  // The tick in which the game removes the dead player. Only then does it drop what was on the
  // cursor and in a crafting grid.
  private Optional<Integer> removedTick = Optional.empty();

  public void register() {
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
    ServerLifecycleEvents.SERVER_STOPPED.register(server -> forget());
  }

  // Empty on a server, and when nothing was dropped since the world opened. Client thread only.
  public CompletableFuture<Optional<DroppedAt>> latest() {
    final IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
    if (server == null) {
      return CompletableFuture.completedFuture(Optional.empty());
    }
    final var latest = new CompletableFuture<Optional<DroppedAt>>();
    server.execute(() ->
        latest.complete(
            diedAt.filter(place -> hasDropped).map(place -> new DroppedAt(place, look(server)))));
    return latest;
  }

  private void loaded(Entity entity, ServerLevel level) {
    if (!(entity instanceof ItemEntity item)) {
      return;
    }
    final Optional<Integer> tick = Optional.of(level.getServer().getTickCount());
    if (dyingTick.equals(tick)) {
      dropping.put(item.getUUID(), Dropped.of(item));
    } else if (removedTick.equals(tick)) {
      dropped.put(item.getUUID(), Dropped.of(item));
      hasDropped = true;
    }
  }

  // The game also unloads an item that still exists, with its chunk.
  private void unloaded(Entity entity) {
    if (entity instanceof LivingEntity living && living.isDeadOrDying() && isOwner(living)) {
      removedTick = Optional.of(living.level().getServer().getTickCount());
      return;
    }
    if (!(entity instanceof ItemEntity item) || !dropped.containsKey(item.getUUID())) {
      return;
    }
    if (item.getRemovalReason() == null || !item.getRemovalReason().shouldDestroy()) {
      dropped.put(item.getUUID(), new Dropped(dropped.get(item.getUUID()).kind(), item));
      return;
    }
    final Dropped removed = dropped.remove(item.getUUID());
    findMerged(item, removed.kind())
        .forEach(merged -> dropped.putIfAbsent(merged.getUUID(), Dropped.of(merged)));
  }

  // The stacks lying nearby that can have taken the item in, as ItemEntity.merge does, which leaves
  // them no older than it. Empty when the item was not emptied, or a player was close enough to
  // pick it up.
  private static List<ItemEntity> findMerged(ItemEntity item, Item kind) {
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
                    && other.getItem().is(kind)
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
    forget();
    dropped.putAll(dropping);
    dropping.clear();
    hasDropped = !dropped.isEmpty();
    final BlockPos position = entity.blockPosition();
    diedAt =
        Optional.of(
            new Place(
                entity.level().dimension().identifier().toString(),
                position.getX(),
                position.getY(),
                position.getZ()));
  }

  private void forget() {
    dropped.clear();
    diedAt = Optional.empty();
    hasDropped = false;
    dyingTick = Optional.empty();
    removedTick = Optional.empty();
  }

  private ItemsLeft look(MinecraftServer server) {
    if (dropped.isEmpty()) {
      return new ItemsLeft.Gone();
    }
    int oldest = 0;
    Optional<Integer> oldestRunning = Optional.empty();
    for (Map.Entry<UUID, Dropped> known : dropped.entrySet()) {
      final ItemEntity item =
          server.overworld().getEntityInAnyDimension(known.getKey()) instanceof ItemEntity loaded
              ? loaded
              : known.getValue().lastSeen();
      oldest = Math.max(oldest, item.getAge());
      if ((isTicking(item) || isNearOwner(item, server.getPlayerList()))
          && !item.level().tickRateManager().isEntityFrozen(item)) {
        oldestRunning = Optional.of(Math.max(oldestRunning.orElse(0), item.getAge()));
      }
    }
    return oldestRunning.isPresent()
        ? new ItemsLeft.Disappearing(timeLeft(oldestRunning.get()))
        : new ItemsLeft.Waiting(timeLeft(oldest));
  }

  private static boolean isTicking(Entity item) {
    return ((ServerLevel) item.level()).isPositionEntityTicking(item.blockPosition());
  }

  // Whether the game runs the item's chunk for the player, as DistanceManager decides. Right after
  // a
  // respawn it has not loaded the chunk again yet.
  private static boolean isNearOwner(ItemEntity item, PlayerList players) {
    final int distance = Math.min(players.getViewDistance(), players.getSimulationDistance());
    return players.getPlayers().stream()
        .filter(DroppedItems::isOwner)
        .anyMatch(owner ->
            owner.level() == item.level()
                && owner.chunkPosition().getChessboardDistance(item.chunkPosition()) <= distance);
  }

  private static Duration timeLeft(int age) {
    return Duration.ofSeconds((LIFETIME_TICKS - age) / TICKS_PER_SECOND);
  }

  // The player on this computer, not a LAN guest.
  private static boolean isOwner(LivingEntity entity) {
    return entity instanceof ServerPlayer player
        && player.level().getServer().isSingleplayerOwner(player.nameAndId());
  }

  // lastSeen keeps its place and age after the game unloads it. kind outlives a merge, which
  // empties
  // the item.
  private record Dropped(Item kind, ItemEntity lastSeen) {
    private static Dropped of(ItemEntity item) {
      return new Dropped(item.getItem().getItem(), item);
    }
  }
}
