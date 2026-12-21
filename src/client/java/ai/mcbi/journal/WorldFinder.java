package ai.mcbi.journal;

import ai.mcbi.mixin.ReportingContextAccessor;
import ai.mcbi.port.GameCalls;
import java.nio.file.Path;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.chat.report.ReportEnvironment;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.world.level.storage.LevelResource;

// Finds which world, server or Realm the player has joined. Client thread only.
final class WorldFinder {
  // Inside a world's save folder, the folder that holds its journal.
  private static final Path SAVE_JOURNAL_FOLDER = Path.of("mcbi", "journal");

  // The game folder's journal folder, which holds one folder per server or Realm.
  private final Path gameJournalFolder;

  WorldFinder(Path gameJournalFolder) {
    this.gameJournalFolder = gameJournalFolder;
  }

  // Empty when the game does not say, as during a replay.
  Optional<WorldToOpen> find(Minecraft minecraft) {
    final IntegratedServer server = minecraft.getSingleplayerServer();
    if (server != null) {
      final Path save = server.getWorldPath(LevelResource.ROOT).normalize();
      return Optional.of(
          world(
              save.resolve(SAVE_JOURNAL_FOLDER),
              new WorldSource.Save(save, GameCalls.seed(server)),
              server.getWorldData().getLevelName()));
    }
    final ServerData serverData = minecraft.getCurrentServer();
    if (serverData == null) {
      return Optional.empty();
    }
    if (serverData.isRealm()) {
      return realmId(minecraft)
          .map(id ->
              world(
                  gameJournalFolder.resolve(WorldKey.forRealm(id).folderName()),
                  new WorldSource.Realm(id),
                  serverData.name));
    }
    return Optional.of(
        world(
            gameJournalFolder.resolve(WorldKey.forServer(serverData.ip).folderName()),
            new WorldSource.Server(serverData.ip),
            serverData.name));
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
}
