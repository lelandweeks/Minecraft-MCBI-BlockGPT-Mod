package ai.mcbi.settings;

import ai.mcbi.access.FeatureAccess;
import ai.mcbi.config.ConfigState;
import ai.mcbi.journal.Journal;
import ai.mcbi.journal.JournalCommand;
import ai.mcbi.journal.JournalRecorder;
import ai.mcbi.journal.JournalStore;
import ai.mcbi.journal.OpenJournal;
import ai.mcbi.journal.Place;
import ai.mcbi.pictures.SavedPicture;
import ai.mcbi.portals.PlaceNames;
import ai.mcbi.portals.PortalLinks;
import ai.mcbi.portals.PortalPage;
import ai.mcbi.portals.PortalRecords;
import ai.mcbi.structures.StructureNames;
import ai.mcbi.yourworld.GameFacts;
import ai.mcbi.yourworld.YourWorld;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelData;

// Works out what the World history and Portals tabs show. Client thread only; the replies come on
// it
// too.
final class TabLoader {
  // The game's ClientLevel starts with this spawn, in the player's own dimension.
  private static final BlockPos SPAWN_BEFORE_SENT = new BlockPos(8, 64, 8);

  private final JournalStore store;
  private final JournalRecorder recorder;
  private final ConfigState config;
  private final FeatureAccess access;
  private final StructureNames names;

  TabLoader(Settings.Sources sources) {
    this.store = sources.store();
    this.recorder = sources.recorder();
    this.config = sources.config();
    this.access = sources.access();
    this.names = sources.names();
  }

  void loadWorld(Consumer<TabState> reply) {
    final ClientLevel level = Minecraft.getInstance().level;
    if (level == null) {
      replyLater(reply, noWorld());
      return;
    }
    final GameFacts game = gameFacts(level);
    final int pausedSeconds = recorder.pausedSeconds();
    load(reply, open -> describeWorld(open.journal(), game, pausedSeconds));
  }

  void loadPortals(Consumer<TabState> reply) {
    if (Minecraft.getInstance().level == null) {
      replyLater(reply, noWorld());
      return;
    }
    load(reply, open -> describePortals(open));
  }

  // page runs on the journal thread, where it may read the journal.
  private void load(Consumer<TabState> reply, Function<OpenJournal, TabState> page) {
    final Minecraft minecraft = Minecraft.getInstance();
    if (!access.isAllowed()) {
      replyLater(reply, message("mcbi.access.not_allowed"));
      return;
    }
    if (!config.current().isJournalEnabled()) {
      final Optional<Path> folder = recorder.memoryFolder();
      store.run(() -> {
        final var off =
            new TabState.MemoryOff(
                folder
                    .filter(held -> Files.exists(held.resolve(JournalStore.EVENTS_FILE)))
                    .isPresent());
        minecraft.execute(() -> reply.accept(off));
      });
      return;
    }
    store.read(
        open -> {
          final TabState loaded = page.apply(open);
          minecraft.execute(() -> reply.accept(loaded));
        },
        closed ->
            minecraft.execute(
                () -> reply.accept(new TabState.Message(JournalCommand.describeClosed(closed)))));
  }

  // Journal thread.
  private TabState describeWorld(Journal journal, GameFacts game, int pausedSeconds) {
    return store
        .sessions()
        .<TabState>map(sessions ->
            new TabState.World(
                YourWorld.describe(
                    journal, sessions.until(Instant.now(), pausedSeconds), names, game)))
        .orElseGet(() -> message("mcbi.tab.unreadable"));
  }

  private static TabState describePortals(OpenJournal open) {
    final PortalRecords records = PortalRecords.read(open);
    final PortalLinks links = PortalLinks.from(records);
    return new TabState.Portals(
        PortalPage.describe(links, PlaceNames.of(open.journal()), Instant.now()),
        groupPictures(records.pictures(), links));
  }

  // The pictures of each portal, newest first, by the position the links give the portal.
  private static Map<Place, List<SavedPicture>> groupPictures(
      List<SavedPicture> pictures, PortalLinks links) {
    return pictures.stream()
        .sorted(Comparator.comparing(SavedPicture::takenAt).reversed())
        .collect(
            Collectors.groupingBy(picture -> links.portalAt(picture.position()).orElseThrow()));
  }

  private static GameFacts gameFacts(ClientLevel level) {
    final Set<String> biomes =
        level.registryAccess().lookupOrThrow(Registries.BIOME).keySet().stream()
            .map(Object::toString)
            .collect(Collectors.toSet());
    return new GameFacts(spawn(level), biomes);
  }

  // Empty while the server has not sent it.
  private static Optional<Place> spawn(ClientLevel level) {
    final LevelData.RespawnData spawn = level.getRespawnData();
    if (spawn.pos().equals(SPAWN_BEFORE_SENT) && spawn.dimension().equals(level.dimension())) {
      return Optional.empty();
    }
    return Optional.of(
        new Place(
            spawn.dimension().identifier().toString(),
            spawn.pos().getX(),
            spawn.pos().getY(),
            spawn.pos().getZ()));
  }

  // On a later task, since a reply rebuilds the tab bar, whose click may still be running.
  private static void replyLater(Consumer<TabState> reply, TabState state) {
    Minecraft.getInstance().schedule(() -> reply.accept(state));
  }

  private static TabState noWorld() {
    return message("mcbi.tab.no_world");
  }

  private static TabState message(String key) {
    return new TabState.Message(Component.translatable(key));
  }
}
