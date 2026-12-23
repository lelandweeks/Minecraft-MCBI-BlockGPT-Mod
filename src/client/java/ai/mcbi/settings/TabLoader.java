package ai.mcbi.settings;

import ai.mcbi.access.FeatureAccess;
import ai.mcbi.config.ConfigState;
import ai.mcbi.journal.JournalCommand;
import ai.mcbi.journal.JournalRecorder;
import ai.mcbi.journal.JournalStore;
import ai.mcbi.journal.OpenJournal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

// Works out what the Your world and Portals tabs show. Client thread only; the replies come on it
// too.
final class TabLoader {
  private final JournalStore store;
  private final JournalRecorder recorder;
  private final ConfigState config;
  private final FeatureAccess access;

  TabLoader(Settings.Sources sources) {
    this.store = sources.store();
    this.recorder = sources.recorder();
    this.config = sources.config();
    this.access = sources.access();
  }

  void loadWorld(Consumer<TabState> reply) {
    if (Minecraft.getInstance().level == null) {
      replyLater(reply, noWorld());
      return;
    }
    load(reply, open -> new TabState.Loading());
  }

  void loadPortals(Consumer<TabState> reply) {
    if (Minecraft.getInstance().level == null) {
      replyLater(reply, noWorld());
      return;
    }
    load(reply, open -> new TabState.Loading());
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
