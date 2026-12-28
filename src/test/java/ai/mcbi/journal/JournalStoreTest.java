package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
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

  @Test
  void aContainerOnASharedWorldIsRecordedOnlyAfterASignThatItIsThePlayers(@TempDir Path folder)
      throws Exception {
    final Place chest = new Place("minecraft:overworld", 1, 64, 2);
    final Place barrel = new Place("minecraft:overworld", 9, 64, 2);
    final Place hopper = new Place("minecraft:overworld", 20, 64, 2);
    final var store =
        new JournalStore(
            new CurrentItemVersions(), new WorldIds(folder.resolve(WorldIds.COMPUTER_FILE)));
    store.open(world(folder.resolve("journal")));

    store.recordIfPlayers(contents(chest));
    store.recordIfPlayers(contents(barrel));
    store.record(new ContainerPlaced(Instant.now(), chest, Optional.empty(), "minecraft:chest"));
    store.recordIfPlayers(contents(chest));
    store.record(new ContainerFilled(Instant.now(), List.of(barrel)));
    store.recordIfPlayers(contents(barrel));
    // A world other players cannot reach.
    store.record(contents(hopper));
    store.shutdown();

    assertEquals(
        List.of(
            "world",
            "container_placed",
            "container_seen",
            "container_filled",
            "container_seen",
            "container_seen"),
        types(folder.resolve("journal")));
  }

  @Test
  void aNewJournalIsWrittenWhileTheOpenOneStaysOpen(@TempDir Path folder) throws Exception {
    final Path first = folder.resolve("first");
    final Path second = folder.resolve("second");
    final var store = openStore(folder, first);

    assertTrue(create(store, second));

    assertEquals(Optional.of(first), store.openFolder());
    assertEquals(List.of("world"), types(second));
    store.shutdown();
  }

  @Test
  void aJournalThatCannotBeWrittenLeavesEverythingAsItWas(@TempDir Path folder) throws Exception {
    final Path first = folder.resolve("first");
    final Path second = folder.resolve("second");
    Files.writeString(second, "a file where the folder should be");
    final var store = openStore(folder, first);

    assertFalse(create(store, second));

    assertEquals(Optional.of(first), store.openFolder());
    assertEquals("a file where the folder should be", Files.readString(second));
    store.shutdown();
  }

  private static JournalStore openStore(Path folder, Path journal) {
    final var store =
        new JournalStore(
            new CurrentItemVersions(), new WorldIds(folder.resolve(WorldIds.COMPUTER_FILE)));
    store.open(world(journal));
    return store;
  }

  private static boolean create(JournalStore store, Path journal) throws Exception {
    final var created = new CompletableFuture<Boolean>();
    store.create(world(journal), created::complete);
    return created.get();
  }

  private static ContainerContents contents(Place place) {
    return new ContainerContents(Instant.now(), List.of(place), "minecraft:chest", List.of());
  }

  private static List<String> types(Path folder) throws Exception {
    return Files.readAllLines(folder.resolve(JournalStore.EVENTS_FILE)).stream()
        .map(line -> JsonParser.parseString(line).getAsJsonObject().get("type").getAsString())
        .toList();
  }

  private static WorldToOpen world(Path folder) {
    return new WorldToOpen(
        folder, new WorldSource.Realm(1, HistoryNumber.FIRST), "Our Realm", "26.4");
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
