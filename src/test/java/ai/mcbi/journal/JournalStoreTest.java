package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
    final var store =
        new JournalStore(
            new CurrentItemVersions(), new WorldIds(folder.resolve(WorldIds.COMPUTER_FILE)));
    store.open(world(first));
    final var recorded = new CompletableFuture<JournalStatus>();
    store.status(recorded::complete);
    recorded.get();
    // A folder where the log should be makes every write to it fail.
    Files.delete(first.resolve(JournalStore.EVENTS_FILE));
    Files.createDirectory(first.resolve(JournalStore.EVENTS_FILE));
    store.record(new ChunkLoaded(Instant.now(), "minecraft:overworld", 0, 0, List.of()));

    store.open(world(second));
    store.shutdown();

    final List<String> lines = Files.readAllLines(second.resolve(JournalStore.EVENTS_FILE));
    assertEquals(1, lines.size());
    assertTrue(lines.getFirst().contains("\"type\":\"world\""), lines.getFirst());
  }

  private static WorldToOpen world(Path folder) {
    return new WorldToOpen(folder, new WorldSource.Realm(1), "Our Realm", "26.4");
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
