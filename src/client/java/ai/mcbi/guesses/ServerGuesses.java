package ai.mcbi.guesses;

import ai.mcbi.Mcbi;
import ai.mcbi.config.ConfigState;
import ai.mcbi.port.ClientGameCalls;
import ai.mcbi.port.GameCalls;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

// Guesses the structures in a chunk that a server sent, unless the server turned that off. Client
// thread only, except for the guessing itself.
public final class ServerGuesses {
  // The whole message a server sends to turn guesses off. The README gives it to server owners.
  public static final String OFF_MESSAGE = "mcbi:no-structure-guesses";

  // Chosen: 5 s at 20 ticks a second, for the server's join messages to arrive before a guess.
  private static final int WAIT_TICKS = 5 * 20;

  private final ConfigState config;
  private final ExecutorService thread =
      Executors.newSingleThreadExecutor(
          task -> Thread.ofPlatform().name("mcbi-guesses").daemon().unstarted(task));
  // Empty until guesses are first needed.
  private Optional<CompletableFuture<StructureGuesser>> guesser = Optional.empty();
  private boolean isOffByServer;
  private int ticksSinceJoin;

  public ServerGuesses(ConfigState config) {
    this.config = config;
  }

  public void register() {
    // A proxy switching servers sends JOIN without DISCONNECT.
    ClientPlayConnectionEvents.JOIN.register((connection, sender, minecraft) -> forgetServer());
    ClientPlayConnectionEvents.DISCONNECT.register((connection, minecraft) -> forgetServer());
    ClientReceiveMessageEvents.ALLOW_GAME.register((message, isOverlay) -> isForPlayer(message));
    ClientTickEvents.END_CLIENT_TICK.register(minecraft -> tick());
  }

  // Whether the server the player is on turned guesses off.
  public boolean isOffByServer() {
    return isOffByServer;
  }

  public boolean canGuess() {
    return isWanted() && guesser.filter(ServerGuesses::isLoaded).isPresent();
  }

  // Call only while canGuess. reply runs on the client thread with the structures' group keys.
  public void guess(ClientLevel level, ChunkPos position, Consumer<Set<String>> reply) {
    final Optional<LevelChunk> chunk = loadedChunk(level, position, 0, 0);
    if (chunk.isEmpty()) {
      reply.accept(Set.of());
      return;
    }
    final StructureGuesser loaded = guesser.orElseThrow().join();
    final ChunkCopy copy = loaded.copy(chunk.get(), (x, z) -> loadedChunk(level, position, x, z));
    thread.execute(() -> {
      final Set<String> keys = guess(loaded, copy);
      Minecraft.getInstance().execute(() -> reply.accept(keys));
    });
  }

  private static Set<String> guess(StructureGuesser loaded, ChunkCopy copy) {
    try {
      return loaded.guess(copy);
    } catch (RuntimeException exception) {
      Mcbi.LOGGER.warn("Could not guess the structures in a chunk", exception);
      return Set.of();
    }
  }

  private static Optional<LevelChunk> loadedChunk(
      ClientLevel level, ChunkPos position, int x, int z) {
    return Optional.ofNullable(
        level
            .getChunkSource()
            .getChunk(
                GameCalls.chunkX(position) + x,
                GameCalls.chunkZ(position) + z,
                ChunkStatus.FULL,
                false));
  }

  private void tick() {
    ticksSinceJoin++;
    if (isWanted() && guesser.isEmpty()) {
      guesser = Optional.of(CompletableFuture.supplyAsync(ServerGuesses::load, thread));
    }
  }

  private static StructureGuesser load() {
    try {
      return StructureGuesser.load();
    } catch (RuntimeException exception) {
      Mcbi.LOGGER.warn("Could not read the structure pieces, so nothing is guessed", exception);
      throw exception;
    }
  }

  private static boolean isLoaded(CompletableFuture<StructureGuesser> loading) {
    return loading.isDone() && !loading.isCompletedExceptionally();
  }

  private boolean isWanted() {
    return config.current().isGuessingOnServers()
        && config.current().isStructureStackShown()
        && !isOffByServer
        && isOnServer()
        && ticksSinceJoin >= WAIT_TICKS;
  }

  // A server, a Realm or a world someone else opened to LAN.
  private static boolean isOnServer() {
    final Minecraft minecraft = Minecraft.getInstance();
    return minecraft.getConnection() != null && !minecraft.hasSingleplayerServer();
  }

  // False keeps the message out of chat. The whole message must be the server's text, since some
  // servers send what players type as messages of their own, with the player's name before it.
  private boolean isForPlayer(Component message) {
    if (!isOnServer() || !message.getString().strip().equals(OFF_MESSAGE)) {
      return true;
    }
    if (!isOffByServer && config.current().isGuessingOnServers()) {
      ClientGameCalls.showOverlay(
          Component.translatable("mcbi.structure_stack.guesses_off_by_server"));
    }
    isOffByServer = true;
    return false;
  }

  private void forgetServer() {
    isOffByServer = false;
    ticksSinceJoin = 0;
  }
}
