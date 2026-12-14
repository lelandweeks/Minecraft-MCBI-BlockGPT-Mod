package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import com.google.gson.JsonObject;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class JournalFileTest {
  private static final String OVERWORLD = "minecraft:overworld";
  private static final String NETHER = "minecraft:the_nether";
  private static final Instant TIME = Instant.parse("2026-12-13T10:15:30Z");
  private static final int DATA_VERSION = 200;
  private static final int OLDER_DATA_VERSION = 100;
  private static final ItemVersions ITEMS = new MarkingItemVersions();

  @Test
  void journalIsRebuiltFromEventsAlone() {
    final List<JournalEvent> events = sampleEvents();

    final Journal rebuilt = loaded(JournalFile.read(Optional.empty(), lines(events), ITEMS));

    assertSameJournal(applied(events), rebuilt);
  }

  @Test
  void stateIsUsedAndOnlyLaterEventsAreApplied() {
    final List<JournalEvent> events = sampleEvents();
    final List<JournalEvent> first = events.subList(0, 3);
    final String state = JournalFile.state(applied(first), first.size(), DATA_VERSION);

    final JournalRead read = JournalFile.read(Optional.of(state), lines(events), ITEMS);

    assertSameJournal(applied(events), loaded(read));
    assertEquals(first.size(), ((JournalRead.Loaded) read).eventCount());
  }

  @Test
  void stateThatCannotBeReadIsRebuiltFromEvents() {
    final List<JournalEvent> events = sampleEvents();

    final Journal rebuilt =
        loaded(JournalFile.read(Optional.of("{\"schema_version\": 2"), lines(events), ITEMS));

    assertSameJournal(applied(events), rebuilt);
  }

  @Test
  void stateMatchesTheJournalItWasWrittenFrom() {
    final Journal journal = applied(sampleEvents());
    final String state = JournalFile.state(journal, sampleEvents().size(), DATA_VERSION);

    assertSameJournal(journal, loaded(JournalFile.read(Optional.of(state), List.of(), ITEMS)));
  }

  @Test
  void itemsFromAnOlderGameAreUpgradedOnRead() {
    final var event =
        new EnderChestContents(TIME, List.of(new StoredItem("{\"id\":\"minecraft:stone\"}")));

    final Journal read =
        loaded(
            JournalFile.read(
                Optional.empty(),
                List.of(JournalFile.eventLine(event, OLDER_DATA_VERSION)),
                ITEMS));

    assertEquals(
        List.of(new StoredItem("{\"id\":\"minecraft:stone\",\"upgraded_from\":100}")),
        read.enderChest().orElseThrow().items());
  }

  @Test
  void eventFromANewerSchemaStopsTheRead() {
    final String line =
        JournalFile.eventLine(sampleEvents().getFirst(), DATA_VERSION)
            .replace("\"schema_version\":3", "\"schema_version\":4");

    assertInstanceOf(
        JournalRead.TooNew.class, JournalFile.read(Optional.empty(), List.of(line), ITEMS));
  }

  @Test
  void stateRebuiltFromTheLogHasTheSameChunkTotals() {
    final List<JournalEvent> events = sampleEvents();
    final String state = JournalFile.state(applied(events), events.size(), DATA_VERSION);

    final Journal fromState = loaded(JournalFile.read(Optional.of(state), lines(events), ITEMS));
    final Journal fromLog = loaded(JournalFile.read(Optional.empty(), lines(events), ITEMS));

    assertEquals(
        List.of(
            new ChunkSeconds(new ChunkPosition(OVERWORLD, -3, 7), 140),
            new ChunkSeconds(new ChunkPosition(NETHER, 0, 0), 30)),
        fromLog.chunkSeconds());
    assertEquals(fromLog.chunkSeconds(), fromState.chunkSeconds());
  }

  @Test
  void aSchemaVersion2JournalReadsWithNoTimeRecorded() {
    final List<JournalEvent> version2Events =
        sampleEvents().stream().filter(event -> !(event instanceof ChunkTime)).toList();
    final List<String> version2Lines =
        lines(version2Events).stream()
            .map(line -> line.replace("\"schema_version\":3", "\"schema_version\":2"))
            .toList();
    final String version2State =
        JournalFile.state(applied(version2Events.subList(0, 3)), 3, DATA_VERSION)
            .replace("\"schema_version\": 3", "\"schema_version\": 2")
            .replace("\"chunk_seconds\": []", "\"chunk_seconds_unused\": []");

    final JournalRead read = JournalFile.read(Optional.of(version2State), version2Lines, ITEMS);

    assertSameJournal(applied(version2Events), loaded(read));
    assertEquals(3, ((JournalRead.Loaded) read).eventCount());
  }

  @Test
  void aSchemaVersion2LogContinuedAtVersion3KeepsEverything() {
    final List<JournalEvent> events = sampleEvents();
    final List<JournalEvent> older =
        events.stream().filter(event -> !(event instanceof ChunkTime)).toList();
    final List<String> lines = new ArrayList<>();
    for (String line : lines(older)) {
      lines.add(line.replace("\"schema_version\":3", "\"schema_version\":2"));
    }
    events.stream()
        .filter(event -> event instanceof ChunkTime)
        .forEach(event -> lines.add(JournalFile.eventLine(event, DATA_VERSION)));

    final Journal read = loaded(JournalFile.read(Optional.empty(), lines, ITEMS));
    final String state = JournalFile.state(read, lines.size(), DATA_VERSION);

    assertSameJournal(applied(events), read);
    assertSameJournal(applied(events), loaded(JournalFile.read(Optional.of(state), lines, ITEMS)));
  }

  @Test
  void chunkTimeInASchemaVersion2LineMakesTheJournalUnreadable() {
    final String line =
        JournalFile.eventLine(sampleEvents().getLast(), DATA_VERSION)
            .replace("\"schema_version\":3", "\"schema_version\":2");

    assertInstanceOf(
        JournalRead.Unreadable.class, JournalFile.read(Optional.empty(), List.of(line), ITEMS));
  }

  @Test
  void brokenEventLineMakesTheJournalUnreadable() {
    final List<String> lines = new ArrayList<>(lines(sampleEvents()));
    lines.add("{\"schema_version\": 2, \"data_version\": 200, \"type\": \"death\"}");

    assertInstanceOf(
        JournalRead.Unreadable.class, JournalFile.read(Optional.empty(), lines, ITEMS));
  }

  private static List<JournalEvent> sampleEvents() {
    final var sword = new StoredItem("{\"id\":\"minecraft:diamond_sword\",\"count\":1}");
    final var book = new StoredItem("{\"id\":\"minecraft:enchanted_book\",\"count\":1}");
    final List<Place> doubleChest =
        ContainerPlaces.doubleChest(new Place(OVERWORLD, 1, 64, 2), 1, 0);
    return List.of(
        new ChunkLoaded(TIME, OVERWORLD, -3, 7, List.of("minecraft:plains", "minecraft:river")),
        new ChunkLoaded(TIME, NETHER, 0, 0, List.of("minecraft:nether_wastes")),
        new StructureSighting(
            TIME,
            "minecraft:village_plains",
            OVERWORLD,
            -4,
            6,
            new BlockBox(-80, 60, 90, -20, 80, 150)),
        new Death(
            TIME,
            new Place(NETHER, 10, 31, -5),
            Optional.of("minecraft:mob_attack"),
            Optional.of("minecraft:zombified_piglin")),
        new Death(TIME, new Place(OVERWORLD, 0, 70, 0), Optional.empty(), Optional.empty()),
        new PortalTrip(TIME, new Place(OVERWORLD, 80, 64, 8), new Place(NETHER, 10, 64, 1)),
        new ContainerContents(TIME, doubleChest, "minecraft:chest", List.of(sword)),
        new ContainerContents(TIME, doubleChest, "minecraft:chest", List.of(sword, book)),
        new ContainerContents(
            TIME, List.of(new Place(NETHER, 5, 40, 5)), "minecraft:barrel", List.of(book)),
        new ContainerGone(TIME, List.of(new Place(NETHER, 5, 40, 5))),
        new EnderChestContents(TIME, List.of(book)),
        new ChunkTime(
            TIME,
            List.of(
                new ChunkSeconds(new ChunkPosition(OVERWORLD, -3, 7), 60),
                new ChunkSeconds(new ChunkPosition(NETHER, 0, 0), 30))),
        new ChunkTime(TIME, List.of(new ChunkSeconds(new ChunkPosition(OVERWORLD, -3, 7), 80))));
  }

  private static List<String> lines(List<JournalEvent> events) {
    return events.stream().map(event -> JournalFile.eventLine(event, DATA_VERSION)).toList();
  }

  private static Journal applied(List<JournalEvent> events) {
    final var journal = new Journal();
    events.forEach(journal::apply);
    return journal;
  }

  private static Journal loaded(JournalRead read) {
    return assertInstanceOf(JournalRead.Loaded.class, read).journal();
  }

  private static void assertSameJournal(Journal expected, Journal actual) {
    assertEquals(expected.chunks(), actual.chunks());
    assertEquals(expected.structures(), actual.structures());
    assertEquals(expected.deaths(), actual.deaths());
    assertEquals(expected.portalTrips(), actual.portalTrips());
    assertEquals(expected.containers(), actual.containers());
    assertEquals(expected.enderChest(), actual.enderChest());
    assertEquals(expected.chunkSeconds(), actual.chunkSeconds());
  }

  // Marks each upgraded item with the data version it came from.
  private static final class MarkingItemVersions implements ItemVersions {
    @Override
    public int current() {
      return DATA_VERSION;
    }

    @Override
    public JsonObject upgrade(JsonObject item, int dataVersion) {
      final JsonObject upgraded = item.deepCopy();
      upgraded.addProperty("upgraded_from", dataVersion);
      return upgraded;
    }
  }
}
