package ai.mcbi.journal;

import ai.mcbi.Mcbi;
import ai.mcbi.mixin.ReportingContextAccessor;
import ai.mcbi.port.GameCalls;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.IntFunction;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.chat.report.ReportEnvironment;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

// Finds which world, server or Realm the player has joined.
public final class WorldFinder {
  // Inside a world's save folder, the folder that holds its journal.
  private static final Path SAVE_JOURNAL_FOLDER = Path.of("mcbi", "journal");

  // The game folder's journal folder, which holds one folder per history of a server or Realm.
  private final Path gameJournalFolder;

  WorldFinder(Path gameJournalFolder) {
    this.gameJournalFolder = gameJournalFolder;
  }

  // The folder in the save that holds the world's journal.
  public static Path journalFolder(MinecraftServer server) {
    return saveFolder(server).resolve(SAVE_JOURNAL_FOLDER);
  }

  private static Path saveFolder(MinecraftServer server) {
    return server.getWorldPath(LevelResource.ROOT).normalize();
  }

  // Empty when the game does not say, as during a replay. Client thread only.
  Optional<WorldToOpen> find(Minecraft minecraft) {
    final IntegratedServer server = minecraft.getSingleplayerServer();
    if (server != null) {
      return Optional.of(
          world(
              journalFolder(server),
              new WorldSource.Save(saveFolder(server), GameCalls.seed(server)),
              server.getWorldData().getLevelName()));
    }
    return findShared(minecraft).map(shared -> world(shared, findCurrentNumber(shared)));
  }

  // A new history of the server or Realm the player is on. Empty in single-player. Client thread
  // only.
  Optional<WorldToOpen> findNewHistory(Minecraft minecraft) {
    return findShared(minecraft).map(shared -> world(shared, findCurrentNumber(shared) + 1));
  }

  // Empty in single-player.
  private static Optional<SharedWorld> findShared(Minecraft minecraft) {
    final ServerData serverData = minecraft.getCurrentServer();
    if (minecraft.getSingleplayerServer() != null || serverData == null) {
      return Optional.empty();
    }
    if (serverData.isRealm()) {
      return realmId(minecraft)
          .map(id ->
              new SharedWorld(
                  serverData.name,
                  number -> new WorldSource.Realm(id, number),
                  number -> WorldKey.forRealm(id, number)));
    }
    return Optional.of(
        new SharedWorld(
            serverData.name,
            number -> new WorldSource.Server(serverData.ip, number),
            number -> WorldKey.forServer(serverData.ip, number)));
  }

  private int findCurrentNumber(SharedWorld shared) {
    if (Files.notExists(gameJournalFolder)) {
      return HistoryNumber.FIRST;
    }
    try (Stream<Path> files = Files.list(gameJournalFolder)) {
      final List<String> names =
          files.filter(Files::isDirectory).map(folder -> folder.getFileName().toString()).toList();
      return HistoryNumber.findCurrent(names, shared.keyOfNumber());
    } catch (IOException | UncheckedIOException exception) {
      Mcbi.LOGGER.warn("Could not list {}: {}", gameJournalFolder, exception.toString());
      return HistoryNumber.FIRST;
    }
  }

  private WorldToOpen world(SharedWorld shared, int number) {
    return world(
        gameJournalFolder.resolve(shared.keyOfNumber().apply(number).folderName()),
        shared.sourceOfNumber().apply(number),
        HistoryNumber.addToName(shared.name(), number));
  }

  private static WorldToOpen world(Path journalFolder, WorldSource source, String name) {
    return new WorldToOpen(journalFolder, source, name, SharedConstants.getCurrentVersion().name());
  }

  private static Optional<Long> realmId(Minecraft minecraft) {
    final var context = (ReportingContextAccessor) (Object) minecraft.getReportingContext();
    return context.mcbi$environment().server() instanceof ReportEnvironment.Server.Realm realm
        ? Optional.of(realm.realmId())
        : Optional.empty();
  }

  // A server or Realm, whose histories each have a number.
  private record SharedWorld(
      String name, IntFunction<WorldSource> sourceOfNumber, IntFunction<WorldKey> keyOfNumber) {}
}
