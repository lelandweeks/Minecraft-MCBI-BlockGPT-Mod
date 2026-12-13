package ai.mcbi.journal;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;

public final class JournalRecorder {
  // Chosen: a server opens a container's screen within a few ticks of the click; 2 s allows lag.
  private static final Duration USE_TO_SCREEN_MAX = Duration.ofSeconds(2);

  private final JournalStore store;

  // Everything below is read and written on the client thread only.
  private boolean isRecording;
  private Optional<LocalPlayer> trackedPlayer = Optional.empty();
  private Optional<VisitedChunk> lastChunk = Optional.empty();
  // The place a nether portal trip left from, until the new dimension has loaded.
  private Optional<Place> tripStart = Optional.empty();
  private Optional<UsedContainer> lastUsedContainer = Optional.empty();

  public JournalRecorder(JournalStore store) {
    this.store = store;
  }

  public void register() {
    ClientPlayConnectionEvents.JOIN.register((connection, sender, minecraft) -> join(minecraft));
    ClientPlayConnectionEvents.DISCONNECT.register((connection, minecraft) -> leave());
    ClientLifecycleEvents.CLIENT_STOPPING.register(minecraft -> store.shutdown());
    ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    UseBlockCallback.EVENT.register(this::useBlock);
    ScreenEvents.AFTER_INIT.register((minecraft, screen, width, height) -> screenOpened(screen));
  }

  private void join(Minecraft minecraft) {
    forgetWorld();
    final Optional<WorldKey> key = worldKey(minecraft);
    isRecording = key.isPresent();
    key.ifPresentOrElse(store::open, store::close);
  }

  private void leave() {
    forgetWorld();
    isRecording = false;
    store.close();
  }

  private void forgetWorld() {
    trackedPlayer = Optional.empty();
    lastChunk = Optional.empty();
    tripStart = Optional.empty();
    lastUsedContainer = Optional.empty();
  }

  private static Optional<WorldKey> worldKey(Minecraft minecraft) {
    final IntegratedServer server = minecraft.getSingleplayerServer();
    if (server != null) {
      final String folder =
          server.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString();
      return Optional.of(WorldKey.forSingleplayer(folder));
    }
    final ServerData serverData = minecraft.getCurrentServer();
    return serverData == null ? Optional.empty() : Optional.of(WorldKey.forServer(serverData.ip));
  }

  private void tick(Minecraft minecraft) {
    final LocalPlayer player = minecraft.player;
    final ClientPacketListener connection = minecraft.getConnection();
    if (!isRecording || player == null || connection == null) {
      return;
    }
    // The game makes a new player object on every respawn and dimension change.
    if (trackedPlayer.isPresent() && trackedPlayer.get() != player) {
      playerReplaced(trackedPlayer.get(), player);
    }
    trackedPlayer = Optional.of(player);
    // False until the player is placed in the new level and the chunks around them have arrived.
    if (!connection.hasClientLoaded()) {
      return;
    }
    if (tripStart.isPresent()) {
      final var trip =
          new PortalTrip(
              tripStart.get(), place(player.level().dimension(), player.blockPosition()));
      store.record(journal -> journal.addPortalTrip(trip));
      tripStart = Optional.empty();
    }
    visitChunk(minecraft, player);
  }

  private void playerReplaced(LocalPlayer oldPlayer, LocalPlayer newPlayer) {
    if (oldPlayer.isDeadOrDying()) {
      // The server sends the death's place with the respawn, as it does for the recovery compass.
      final Optional<GlobalPos> deathPlace = newPlayer.getLastDeathLocation();
      if (deathPlace.isPresent()) {
        final var death =
            new Death(place(deathPlace.get().dimension(), deathPlace.get().pos()), Instant.now());
        store.record(journal -> journal.addDeath(death));
      }
      return;
    }
    if (isNetherPortalTrip(oldPlayer, newPlayer)) {
      tripStart = Optional.of(place(oldPlayer.level().dimension(), oldPlayer.blockPosition()));
    }
  }

  // The game's own test for showing the nether portal loading screen, plus the player standing in
  // a nether portal, which leaves out commands that move a player into or out of the Nether.
  private static boolean isNetherPortalTrip(LocalPlayer oldPlayer, LocalPlayer newPlayer) {
    final ResourceKey<Level> from = oldPlayer.level().dimension();
    final ResourceKey<Level> to = newPlayer.level().dimension();
    final boolean touchesNether = from == Level.NETHER || to == Level.NETHER;
    // The intensity rises only while the player stands in a portal and falls within a second after.
    final boolean wasInNetherPortal =
        oldPlayer.getActivePortalLocalTransition() == Portal.Transition.CONFUSION
            && oldPlayer.portalEffectIntensity > 0;
    return from != to && touchesNether && wasInNetherPortal;
  }

  private void visitChunk(Minecraft minecraft, LocalPlayer player) {
    final ResourceKey<Level> dimension = player.level().dimension();
    final ChunkPos chunk = player.chunkPosition();
    final var visited = new VisitedChunk(dimension, chunk);
    if (lastChunk.equals(Optional.of(visited))) {
      return;
    }
    // Null until the chunk's data arrives; the visit is then recorded on a later tick.
    final LevelChunk levelChunk =
        player.level().getChunkSource().getChunk(chunk.x(), chunk.z(), false);
    if (levelChunk == null) {
      return;
    }
    lastChunk = Optional.of(visited);
    final var visit = new ChunkVisit(id(dimension), chunk.x(), chunk.z(), biomes(levelChunk));
    store.record(journal -> journal.addChunk(visit));
    final IntegratedServer server = minecraft.getSingleplayerServer();
    if (server != null) {
      recordStructures(server, dimension, chunk);
    }
  }

  // A chunk keeps a biome for every 4x4x4 block cell, so it often holds several.
  private static List<String> biomes(LevelChunk chunk) {
    final Set<String> biomes = new TreeSet<>();
    for (LevelChunkSection section : chunk.getSections()) {
      section
          .getBiomes()
          .getAll(biome -> biome.getRegisteredNameIfPresent().ifPresent(biomes::add));
    }
    return List.copyOf(biomes);
  }

  // Structures exist only on the server, so they are read only from the game's own integrated one.
  private void recordStructures(
      IntegratedServer server, ResourceKey<Level> dimension, ChunkPos chunk) {
    server.execute(() -> {
      final ServerLevel level = server.getLevel(dimension);
      if (level == null) {
        return;
      }
      final List<StructureSighting> found =
          StructureSightings.reaching(level, chunk, Instant.now());
      store.record(journal -> found.forEach(journal::addStructure));
    });
  }

  private InteractionResult useBlock(
      Player player, Level level, InteractionHand hand, BlockHitResult hit) {
    if (!level.isClientSide() || !isRecording) {
      return InteractionResult.PASS;
    }
    final BlockPos pos = hit.getBlockPos();
    final BlockState state = level.getBlockState(pos);
    final boolean isEnderChest = state.is(Blocks.ENDER_CHEST);
    if (!isEnderChest && !(level.getBlockEntity(pos) instanceof Container)) {
      lastUsedContainer = Optional.empty();
      return InteractionResult.PASS;
    }
    lastUsedContainer =
        Optional.of(
            new UsedContainer(
                place(level.dimension(), pos),
                BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(),
                isEnderChest,
                System.nanoTime()));
    return InteractionResult.PASS;
  }

  // The client does not know which block a screen belongs to, so a container screen is matched to
  // the container block the player used just before it opened.
  private void screenOpened(Screen screen) {
    final boolean isPlayerInventory =
        screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen;
    if (!(screen instanceof AbstractContainerScreen<?> containerScreen) || isPlayerInventory) {
      return;
    }
    final Optional<UsedContainer> used = lastUsedContainer.filter(JournalRecorder::isRecent);
    lastUsedContainer = Optional.empty();
    // Read on close, so the record holds what the container kept once the player was done.
    used.ifPresent(container ->
        ScreenEvents.remove(screen)
            .register(closed -> recordContents(container, containerScreen.getMenu())));
  }

  private static boolean isRecent(UsedContainer container) {
    return System.nanoTime() - container.usedAtNanos() <= USE_TO_SCREEN_MAX.toNanos();
  }

  private void recordContents(UsedContainer container, AbstractContainerMenu menu) {
    final List<StoredItem> items = new ArrayList<>();
    for (Slot slot : menu.slots) {
      if (!(slot.container instanceof Inventory) && slot.hasItem()) {
        items.add(ItemReader.read(slot.getItem()));
      }
    }
    if (container.isEnderChest()) {
      store.record(journal -> journal.putEnderChest(items));
      return;
    }
    final var contents = new ContainerContents(container.place(), container.blockId(), items);
    store.record(journal -> journal.putContainer(contents));
  }

  private static Place place(ResourceKey<Level> dimension, BlockPos pos) {
    return new Place(id(dimension), pos.getX(), pos.getY(), pos.getZ());
  }

  private static String id(ResourceKey<Level> dimension) {
    return dimension.identifier().toString();
  }

  private record VisitedChunk(ResourceKey<Level> dimension, ChunkPos chunk) {}

  private record UsedContainer(
      Place place, String blockId, boolean isEnderChest, long usedAtNanos) {}
}
