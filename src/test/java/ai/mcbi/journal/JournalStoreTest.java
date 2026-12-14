package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertFalse;

import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JournalStoreTest {
  private static final int DATA_VERSION = 200;

  @Test
  void eventsThatFailedToSaveAreNotAddedToTheNextJournal(@TempDir Path folder) throws Exception {
    final Path first = folder.resolve("first");
    final Path second = folder.resolve("second");
    final var store = new JournalStore(new CurrentItemVersions());
    store.open(first);
    store.record(new ChunkLoaded(Instant.now(), "minecraft:overworld", 0, 0, List.of()));
    final var recorded = new CompletableFuture<JournalStatus>();
    store.status(recorded::complete);
    recorded.get();
    // A folder where the log should be makes every write to it fail.
    Files.createDirectories(first.resolve(JournalStore.EVENTS_FILE));

    store.open(second);
    store.shutdown();

    assertFalse(Files.exists(second.resolve(JournalStore.EVENTS_FILE)));
  }

  private static final class CurrentItemVersions implements ItemVersions {
    @Override
    public int current() {
      return DATA_VERSION;
    }

    @Override
    public JsonObject upgrade(JsonObject item, int dataVersion) {
      return item;
    }
  }
}
