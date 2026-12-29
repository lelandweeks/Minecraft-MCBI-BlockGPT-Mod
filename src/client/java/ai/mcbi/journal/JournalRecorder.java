package ai.mcbi.journal;

import ai.mcbi.config.Config;
import ai.mcbi.config.ConfigState;
import ai.mcbi.port.GameCalls;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractMountInventoryMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

public final class JournalRecorder {
  // Chosen: a server opens a container's screen within a few ticks of the click; 2 s allows lag.
  private static final Duration CLICK_TO_SCREEN_MAX = Duration.ofSeconds(2);

  // Chosen: a full 32-chunk render distance of new chunks, 4225 of them, is looked up in about 7 s
  // without lengthening any one server tick much.
  private static final int STRUCTURE_LOOKUPS_PER_TICK = 32;

  // Chosen: once a second, the most often anything other than drawing may run.
  private static final Duration CHECK_INTERVAL = Duration.ofSeconds(1);

  private final JournalStore store;
  private final ItemFormat items;
  private final WorldFinder worldFinder;
  private final ConfigState config;

  // Everything below is read and written on the client thread only.
  private final NewChunks newChunks = new NewChunks();
  private final ChunkTimer chunkTimer = new ChunkTimer();
  private final TrailSampler trail = new TrailSampler();
  private final PauseTimer pauseTimer = new PauseTimer();
  private final VillagerScreens villagerScreens = new VillagerScreens();
  private final VillagerFollower villagerFollower = new VillagerFollower();
  private final PlacedContainers placedContainers = new PlacedContainers();
  private final TripFollower tripFollower = new TripFollower();
  // Empty once the player is known to have put an item into it.
  private Optional<OpenContainer> openContainer = Optional.empty();
  // What killed trackedPlayer on a server, from the moment they die.
  private Optional<DamageSource> deathSource = Optional.empty();
  private boolean isRecording;
  private boolean isJournalEnabled;
  private Optional<LocalPlayer> trackedPlayer = Optional.empty();
  private Optional<BlockClick> lastClick = Optional.empty();
  private Optional<Screen> watchedScreen = Optional.empty();
  private long lastCheckNanos = System.nanoTime();
  private final LocateRequests locateRequests = new LocateRequests();
  // Takes where the player died and where they are now.
  private BiConsumer<Place, Place> respawnListener = (death, player) -> {};
  // Where the player died, from the respawn until the world has loaded around them.
  private Optional<Place> respawnedFrom = Optional.empty();

  public JournalRecorder(
      JournalStore store, ItemFormat items, Path gameJournalFolder, ConfigState config) {
    this.store = store;
    this.items = items;
    this.worldFinder = new WorldFinder(gameJournalFolder);
    this.config = config;
    this.isJournalEnabled = config.current().isJournalEnabled();
  }

  public void register() {
    config.listen(this::configChanged);
    ClientPlayConnectionEvents.JOIN.register((connection, sender, minecraft) -> join(minecraft));
    ClientPlayConnectionEvents.DISCONNECT.register((connection, minecraft) -> leave());
    ClientLifecycleEvents.CLIENT_STOPPING.register(minecraft -> leave());
    ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    PlayerMovedByServer.EVENT.register(trail::movedByServer);
    ClientChunkEvents.CHUNK_LOAD.register(this::chunkLoaded);
    UseBlockCallback.EVENT.register(this::useBlock);
    UseEntityCallback.EVENT.register(this::useEntity);
    ClientSendMessageEvents.COMMAND.register(this::commandSent);
    ClientReceiveMessageEvents.GAME.register(this::gameMessageShown);
    ServerLivingEntityEvents.AFTER_DEATH.register(this::died);
    ScreenEvents.AFTER_INIT.register(
        (minecraft, screen, width, height) -> screenOpened(minecraft, screen));
  }

  // Called on the client thread after each respawn while world history records. Set before the
  // first
  // world opens.
  public void onRespawn(BiConsumer<Place, Place> listener) {
    respawnListener = listener;
  }

  // Where world history of the open world is kept, whether it is on or not. Client thread only.
  public Optional<Path> memoryFolder() {
    return worldFinder.find(Minecraft.getInstance()).map(WorldToOpen::journalFolder);
  }

  // Leaves the open history of the server or Realm the player is on as it is, and starts an empty
  // one. reply runs on the client thread, with false when the new one could not be written and the
  // old one stays open. Client thread only.
  public void startNewHistory(Consumer<Boolean> reply) {
    final Minecraft minecraft = Minecraft.getInstance();
    worldFinder
        .findNewHistory(minecraft)
        .ifPresent(world ->
            store.create(
                world,
                isCreated ->
                    minecraft.execute(() -> {
                      if (isCreated) {
                        openNewHistory(minecraft, world);
                      }
                      // After the new history has opened.
                      store.run(() -> minecraft.execute(() -> reply.accept(isCreated)));
                    })));
  }

  private void openNewHistory(Minecraft minecraft, WorldToOpen world) {
    // The player can have left meanwhile. The new history then opens when they come back.
    if (isRecording && worldFinder.find(minecraft).equals(Optional.of(world))) {
      join(minecraft);
      recordHeldChunks(minecraft);
    }
  }

  // How long the game was paused in the session being played. Client thread only.
  public int pausedSeconds() {
    return pauseTimer.wholeSeconds();
  }

  // A proxy switching servers sends JOIN without DISCONNECT, so the session before ends here.
  private void join(Minecraft minecraft) {
    endSession();
    forgetWorld();
    final Optional<WorldToOpen> world =
        isJournalEnabled ? worldFinder.find(minecraft) : Optional.empty();
    isRecording = world.isPresent();
    world.ifPresentOrElse(store::open, store::close);
    if (isRecording) {
      store.record(new SessionStart(Instant.now()));
    }
  }

  private void leave() {
    endSession();
    forgetWorld();
    isRecording = false;
    store.close();
  }

  private void configChanged(Config changed) {
    if (changed.isJournalEnabled() == isJournalEnabled) {
      return;
    }
    isJournalEnabled = changed.isJournalEnabled();
    final Minecraft minecraft = Minecraft.getInstance();
    if (!isJournalEnabled) {
      leave();
      return;
    }
    if (minecraft.getConnection() != null) {
      join(minecraft);
      recordHeldChunks(minecraft);
    }
  }

  // Chunks the client loaded before the journal opened do not load again, so each one it still
  // holds is recorded as if it had just loaded.
  private void recordHeldChunks(Minecraft minecraft) {
    final ClientLevel level = minecraft.level;
    final LocalPlayer player = minecraft.player;
    if (level == null || player == null) {
      return;
    }
    final var center =
        new ChunkPosition(
            id(level.dimension()),
            GameCalls.chunkX(player.chunkPosition()),
            GameCalls.chunkZ(player.chunkPosition()));
    for (ChunkPosition position :
        HeldChunks.around(center, minecraft.options.getEffectiveRenderDistance())) {
      final LevelChunk chunk =
          level.getChunkSource().getChunk(position.x(), position.z(), ChunkStatus.FULL, false);
      if (chunk != null) {
        chunkLoaded(level, chunk);
      }
    }
  }

  private void endSession() {
    if (isRecording) {
      final ClientLevel level = Minecraft.getInstance().level;
      if (level != null) {
        placedContainers.takeAll(level).forEach(store::record);
      }
      villagerFollower.takeAll(store.villagerPlaces()).forEach(store::record);
      tripFollower.finish().ifPresent(store::record);
      recordRemainingTime();
      store.record(new SessionEnd(Instant.now(), pauseTimer.wholeSeconds()));
    }
  }

  private void recordRemainingTime() {
    final List<ChunkSeconds> remaining = chunkTimer.stop();
    if (!remaining.isEmpty()) {
      store.record(new ChunkTime(Instant.now(), remaining));
    }
  }

  private void forgetWorld() {
    chunkTimer.start(System.nanoTime());
    trail.restart();
    pauseTimer.start();
    villagerScreens.forgetWorld();
    villagerFollower.forgetWorld();
    placedContainers.forgetWorld();
    tripFollower.forgetWorld();
    openContainer = Optional.empty();
    deathSource = Optional.empty();
    trackedPlayer = Optional.empty();
    newChunks.clear();
    respawnedFrom = Optional.empty();
    lastClick = Optional.empty();
    watchedScreen = Optional.empty();
    locateRequests.clear();
  }

  private void tick(Minecraft minecraft) {
    final LocalPlayer player = minecraft.player;
    final ClientPacketListener connection = minecraft.getConnection();
    if (!isRecording) {
      return;
    }
    pauseTimer.tick(minecraft.isPaused(), Instant.now());
    if (player == null || connection == null) {
      villagerFollower.stopWaiting();
      recordDueTime(chunkTimer.skip(System.nanoTime()));
      return;
    }
    // The game makes a new player object on every respawn and dimension change.
    if (trackedPlayer.isPresent() && trackedPlayer.get() != player) {
      playerReplaced(trackedPlayer.get(), player);
    }
    trackedPlayer = Optional.of(player);
    if (!player.isDeadOrDying()) {
      deathSource = Optional.empty();
    } else if (deathSource.isEmpty()) {
      deathSource = Optional.ofNullable(player.getLastDamageSource());
    }
    // False until the player is placed in the new level and the chunks around them have arrived.
    if (!connection.hasClientLoaded()) {
      villagerFollower.stopWaiting();
      recordDueTime(chunkTimer.skip(System.nanoTime()));
      return;
    }
    countTime(minecraft, player);
    recordTrail(player);
    villagerScreens.tick(player).ifPresent(store::record);
    placedContainers.takeConfirmed(player.level()).forEach(store::record);
    if (openContainer.isPresent() && openContainer.get().look(player)) {
      recordFilled(openContainer.get());
    }
    tripFollower.arrive(player).ifPresent(store::record);
    if (respawnedFrom.isPresent()) {
      respawnListener.accept(
          respawnedFrom.get(), place(player.level().dimension(), player.blockPosition()));
      respawnedFrom = Optional.empty();
    }
    lookUpStructures(minecraft);
    if (System.nanoTime() - lastCheckNanos >= CHECK_INTERVAL.toNanos()) {
      lastCheckNanos = System.nanoTime();
      checkContainers(player);
      if (minecraft.isPaused()) {
        villagerFollower.stopWaiting();
      } else {
        villagerFollower
            .check(minecraft.level, player, store.villagerPlaces())
            .forEach(store::record);
      }
      recordCarriedMaps(minecraft, player);
    }
  }

  // isPaused is true only while a single-player game not open to LAN shows a pausing screen or
  // overlay.
  private void countTime(Minecraft minecraft, LocalPlayer player) {
    final long now = System.nanoTime();
    if (minecraft.isPaused()) {
      recordDueTime(chunkTimer.skip(now));
      return;
    }
    final ChunkPosition chunk =
        new ChunkPosition(
            id(player.level().dimension()),
            GameCalls.chunkX(player.chunkPosition()),
            GameCalls.chunkZ(player.chunkPosition()));
    recordDueTime(chunkTimer.count(chunk, now));
  }

  private void recordTrail(LocalPlayer player) {
    final Place position = place(player.level().dimension(), player.blockPosition());
    if (trail.isPoint(position)) {
      store.record(new TrailPoint(Instant.now(), position));
    }
  }

  private void recordDueTime(Optional<List<ChunkSeconds>> due) {
    if (due.isPresent()) {
      store.record(new ChunkTime(Instant.now(), due.get()));
    }
  }

  private void playerReplaced(LocalPlayer oldPlayer, LocalPlayer newPlayer) {
    tripFollower.finish().ifPresent(store::record);
    if (oldPlayer.isDeadOrDying()) {
      // The server sends the death's place with the respawn, as it does for the recovery compass.
      respawnedFrom =
          newPlayer.getLastDeathLocation().map(death -> place(death.dimension(), death.pos()));
      // In single-player, died records the death with its cause instead.
      if (Minecraft.getInstance().getSingleplayerServer() == null) {
        respawnedFrom.ifPresent(death -> recordDeath(death, oldPlayer));
      }
      deathSource = Optional.empty();
      return;
    }
    if (isNetherPortalTrip(oldPlayer, newPlayer)) {
      tripFollower.leave(oldPlayer);
    }
  }

  private void recordDeath(Place death, LocalPlayer oldPlayer) {
    final Optional<DamageSource> source =
        deathSource.or(() -> Optional.ofNullable(oldPlayer.getLastDamageSource()));
    store.record(
        new Death(
            Instant.now(),
            death,
            source.flatMap(JournalRecorder::cause),
            source.flatMap(JournalRecorder::killer)));
  }

  // Integrated server thread. The owner is the player on this computer, not a LAN guest.
  private void died(LivingEntity entity, DamageSource source) {
    if (!(entity instanceof ServerPlayer player)
        || !player.level().getServer().isSingleplayerOwner(player.nameAndId())) {
      return;
    }
    store.record(
        new Death(
            Instant.now(),
            place(player.level().dimension(), player.blockPosition()),
            cause(source),
            killer(source)));
  }

  private static Optional<String> cause(DamageSource source) {
    return source.typeHolder().unwrapKey().map(key -> key.identifier().toString());
  }

  private static Optional<String> killer(DamageSource source) {
    return Optional.ofNullable(source.getEntity())
        .map(killer -> BuiltInRegistries.ENTITY_TYPE.getKey(killer.getType()).toString());
  }

  // The game's own test for showing the nether portal loading screen, plus the player standing in
  // a nether portal, which leaves out commands that move a player into or out of the Nether.
  private static boolean isNetherPortalTrip(LocalPlayer oldPlayer, LocalPlayer newPlayer) {
    final ResourceKey<Level> from = oldPlayer.level().dimension();
    final ResourceKey<Level> to = newPlayer.level().dimension();
    final boolean touchesNether = from == Level.NETHER || to == Level.NETHER;
    return from != to
        && touchesNether
        && (hadPortalEffect(oldPlayer) || touchesNetherPortal(oldPlayer));
  }

  // The intensity rises only while the player stands in a portal and falls within a second after.
  private static boolean hadPortalEffect(LocalPlayer player) {
    return player.getActivePortalLocalTransition() == Portal.Transition.CONFUSION
        && player.portalEffectIntensity > 0;
  }

  // In creative mode the server can move the player before the client's first tick in the portal,
  // which starts the effect.
  private static boolean touchesNetherPortal(LocalPlayer player) {
    return player
        .level()
        .getBlockStates(player.getBoundingBox())
        .anyMatch(state -> state.is(Blocks.NETHER_PORTAL));
  }

  // Each chunk the server sends, the whole render distance, not only the ones the player enters.
  private void chunkLoaded(ClientLevel level, LevelChunk chunk) {
    if (!isRecording) {
      return;
    }
    final var position =
        new ChunkPosition(
            id(level.dimension()),
            GameCalls.chunkX(chunk.getPos()),
            GameCalls.chunkZ(chunk.getPos()));
    if (!newChunks.markLoaded(position)) {
      return;
    }
    store.record(
        new ChunkLoaded(
            Instant.now(), position.dimension(), position.x(), position.z(), biomes(chunk)));
    if (Minecraft.getInstance().getSingleplayerServer() != null) {
      newChunks.awaitStructures(position);
    }
  }

  // A chunk keeps a biome for every 4x4x4 block cell, so it often holds several.
  private static List<String> biomes(LevelChunk chunk) {
    final Set<String> biomes = new TreeSet<>();
    for (LevelChunkSection section : chunk.getSections()) {
      section
          .getBiomes()
          .getAll(
              biome -> biome.unwrapKey().ifPresent(key -> biomes.add(key.identifier().toString())));
    }
    return List.copyOf(biomes);
  }

  // Structures exist only on the server, so they are read only from the game's own integrated one.
  private void lookUpStructures(Minecraft minecraft) {
    final IntegratedServer server = minecraft.getSingleplayerServer();
    if (server == null) {
      return;
    }
    final List<ChunkPosition> chunks = newChunks.takeAwaitingStructures(STRUCTURE_LOOKUPS_PER_TICK);
    if (chunks.isEmpty()) {
      return;
    }
    final Instant now = Instant.now();
    server.execute(() ->
        chunks.forEach(
            chunk -> StructureSightings.reaching(server, chunk, now).forEach(store::record)));
  }

  private void checkContainers(LocalPlayer player) {
    final Instant time = Instant.now();
    for (List<Place> places :
        RemovedContainers.find(player.level(), player, store.containerPlaces())) {
      store.record(new ContainerGone(time, places));
    }
  }

  private void recordCarriedMaps(Minecraft minecraft, LocalPlayer player) {
    final IntegratedServer server = minecraft.getSingleplayerServer();
    if (server == null) {
      return;
    }
    final UUID playerId = player.getUUID();
    final Instant now = Instant.now();
    server.execute(() -> {
      final ServerPlayer serverPlayer = server.getPlayerList().getPlayer(playerId);
      if (serverPlayer != null) {
        CarriedMaps.findTargets(serverPlayer, now).forEach(store::record);
      }
    });
  }

  // A command can open a screen, such as a server's /enderchest, that is not the clicked block's.
  private void commandSent(String command) {
    lastClick = Optional.empty();
    villagerScreens.forgetClicks();
    final ClientLevel level = Minecraft.getInstance().level;
    if (level != null) {
      locateRequests.commandSent(command, id(level.dimension()));
    }
  }

  private void gameMessageShown(Component message, boolean isOverlay) {
    final ClientLevel level = Minecraft.getInstance().level;
    if (!isRecording || level == null) {
      return;
    }
    LocateAnswer.readNotFound(message).ifPresent(locateRequests::searchFailed);
    LocateAnswer.read(message, id(level.dimension()), Instant.now())
        .filter(locateRequests::takeAnswer)
        .ifPresent(store::record);
  }

  // Every click replaces the last, so a screen is matched only to the block clicked just before.
  private InteractionResult useBlock(
      Player player, Level level, InteractionHand hand, BlockHitResult hit) {
    if (!level.isClientSide() || !isRecording) {
      return InteractionResult.PASS;
    }
    villagerScreens.forgetClicks();
    placedContainers.clicked(player, level, hand, hit);
    final BlockPos pos = hit.getBlockPos();
    final BlockState state = level.getBlockState(pos);
    final var block =
        new ContainerOrigin.Placed(
            ContainerOrigins.places(level.dimension(), pos, state),
            ContainerOrigins.blockId(state));
    lastClick = Optional.of(new BlockClick(block, System.nanoTime()));
    return InteractionResult.PASS;
  }

  // An entity's screen, such as a donkey's or a chest boat's, is not the clicked block's.
  private InteractionResult useEntity(
      Player player, Level level, InteractionHand hand, Entity entity, EntityHitResult hit) {
    if (level.isClientSide()) {
      lastClick = Optional.empty();
      villagerScreens.entityClicked(entity);
    }
    return InteractionResult.PASS;
  }

  private void screenOpened(Minecraft minecraft, Screen screen) {
    if (!isRecording
        || !(screen instanceof AbstractContainerScreen<?> containerScreen)
        || !isTyped(containerScreen)
        || watchedScreen.equals(Optional.of(screen))) {
      return;
    }
    watchedScreen = Optional.of(screen);
    final AbstractContainerMenu menu = containerScreen.getMenu();
    final CompletableFuture<Optional<ContainerOrigin>> origin = origin(minecraft, menu);
    lastClick = Optional.empty();
    placedContainers.takeAll(minecraft.level).forEach(store::record);
    final var opened = new OpenContainer(menu, origin, isShared(minecraft), new PutDetector());
    openContainer = Optional.of(opened);
    // Taken now: the level may be gone by the time the screen closes on a disconnect.
    final RegistryAccess registries = minecraft.level.registryAccess();
    // Read on close, so the record holds what the container kept once the player was done.
    ScreenEvents.remove(screen)
        .register(closed -> {
          final List<StoredItem> contents = items(registries, menu);
          if (minecraft.player != null) {
            opened.look(minecraft.player);
          }
          openContainer = Optional.empty();
          final boolean hasPut = opened.puts().hasPut();
          origin.thenAccept(
              found -> found.ifPresent(source -> recordClosed(opened, source, hasPut, contents)));
        });
  }

  // Other players can reach the containers of a server, a Realm or a world opened to LAN.
  private static boolean isShared(Minecraft minecraft) {
    final IntegratedServer server = minecraft.getSingleplayerServer();
    return server == null || server.isPublished();
  }

  private void recordFilled(OpenContainer filled) {
    openContainer = Optional.empty();
    filled.origin().thenAccept(origin -> origin.ifPresent(this::recordFilled));
  }

  private void recordFilled(ContainerOrigin origin) {
    if (origin instanceof ContainerOrigin.Placed placed) {
      store.record(new ContainerFilled(Instant.now(), placed.places()));
    }
  }

  // The sign comes first, since on a shared world the contents are recorded only after one.
  private void recordClosed(
      OpenContainer opened, ContainerOrigin origin, boolean hasPut, List<StoredItem> contents) {
    if (hasPut) {
      recordFilled(origin);
    }
    recordContents(opened, origin, contents);
  }

  // The game builds these menus without a type, and asking for one throws.
  private static boolean isTyped(AbstractContainerScreen<?> screen) {
    final AbstractContainerMenu menu = screen.getMenu();
    return !(screen instanceof CreativeModeInventoryScreen
        || menu instanceof InventoryMenu
        || menu instanceof AbstractMountInventoryMenu);
  }

  // The integrated server knows which block an open menu belongs to. A remote server does not
  // say, so there the screen is matched to the clicked block only when its type fits that block,
  // and is not recorded otherwise.
  private CompletableFuture<Optional<ContainerOrigin>> origin(
      Minecraft minecraft, AbstractContainerMenu menu) {
    final IntegratedServer server = minecraft.getSingleplayerServer();
    if (server == null) {
      final String screenId = BuiltInRegistries.MENU.getKey(menu.getType()).toString();
      final Optional<ContainerOrigin.Placed> clicked =
          lastClick.filter(JournalRecorder::isRecent).map(BlockClick::block);
      return CompletableFuture.completedFuture(ContainerOrigins.fromClick(screenId, clicked));
    }
    final UUID playerId = minecraft.player.getUUID();
    final int containerId = menu.containerId;
    final var origin = new CompletableFuture<Optional<ContainerOrigin>>();
    server.execute(
        () -> origin.complete(ContainerOrigins.fromServer(server, playerId, containerId)));
    return origin;
  }

  private static boolean isRecent(BlockClick click) {
    return System.nanoTime() - click.clickedAtNanos() <= CLICK_TO_SCREEN_MAX.toNanos();
  }

  private List<StoredItem> items(RegistryAccess registries, AbstractContainerMenu menu) {
    final List<StoredItem> contents = new ArrayList<>();
    for (Slot slot : menu.slots) {
      if (!(slot.container instanceof Inventory) && slot.hasItem()) {
        items.encode(slot.getItem(), registries).ifPresent(contents::add);
      }
    }
    return contents;
  }

  // The ender chest is the player's own on any world.
  private void recordContents(
      OpenContainer opened, ContainerOrigin origin, List<StoredItem> contents) {
    switch (origin) {
      case ContainerOrigin.EnderChest enderChest ->
          store.record(EnderChestContents.recorded(Instant.now(), contents));
      case ContainerOrigin.Placed placed -> {
        final var recorded =
            new ContainerContents(Instant.now(), placed.places(), placed.blockId(), contents);
        if (opened.isShared()) {
          store.recordIfPlayers(recorded);
        } else {
          store.record(recorded);
        }
      }
    }
  }

  static Place place(ResourceKey<Level> dimension, BlockPos pos) {
    return new Place(id(dimension), pos.getX(), pos.getY(), pos.getZ());
  }

  private static String id(ResourceKey<Level> dimension) {
    return dimension.identifier().toString();
  }

  private record BlockClick(ContainerOrigin.Placed block, long clickedAtNanos) {}
}
