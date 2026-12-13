package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class JournalFileTest {
  private static final String OVERWORLD = "minecraft:overworld";
  private static final String NETHER = "minecraft:the_nether";
  private static final Instant TIME = Instant.parse("2026-12-13T10:15:30Z");

  @Test
  void writtenJournalReadsBackTheSame() {
    final Journal written = sampleJournal();

    final Journal read = load(JournalFile.write(written));

    assertEquals(written.chunks(), read.chunks());
    assertEquals(written.structures(), read.structures());
    assertEquals(written.deaths(), read.deaths());
    assertEquals(written.portalTrips(), read.portalTrips());
    assertEquals(written.containers(), read.containers());
    assertEquals(written.enderChest(), read.enderChest());
  }

  @Test
  void readJournalHasNothingUnsaved() {
    assertFalse(load(JournalFile.write(sampleJournal())).hasUnsavedChanges());
  }

  @Test
  void itemWithOnlyIdAndCountReadsWithDefaults() {
    final String text =
        """
        {"schema_version": 1, "chunks": [], "structures": [], "deaths": [], "portal_trips": [],
         "containers": [{"places": [],
                         "items": [{"id": "minecraft:stone", "count": 64}]}]}
        """;

    final StoredItem item = load(text).containers().getFirst().items().getFirst();

    assertEquals(
        new StoredItem("minecraft:stone", 64, List.of(), List.of(), 0, Optional.empty(), List.of()),
        item);
  }

  @Test
  void newerSchemaVersionIsTooNew() {
    final JournalRead read = JournalFile.read("{\"schema_version\": 2}");

    assertEquals(new JournalRead.TooNew(2), read);
  }

  @Test
  void missingSchemaVersionIsUnreadable() {
    assertInstanceOf(JournalRead.Unreadable.class, JournalFile.read(journalWithoutSchemaVersion()));
  }

  @Test
  void olderSchemaVersionIsUnreadable() {
    assertInstanceOf(JournalRead.Unreadable.class, JournalFile.read("{\"schema_version\": 0}"));
  }

  @Test
  void fractionalSchemaVersionIsUnreadable() {
    assertInstanceOf(JournalRead.Unreadable.class, JournalFile.read("{\"schema_version\": 1.5}"));
  }

  @Test
  void fieldOfTheWrongTypeIsUnreadable() {
    final String text =
        """
        {"schema_version": 1, "chunks": [{"dimension": "minecraft:overworld", "x": "4", "z": 2,
         "biomes": []}], "structures": [], "deaths": [], "portal_trips": [], "containers": []}
        """;

    assertInstanceOf(JournalRead.Unreadable.class, JournalFile.read(text));
  }

  @Test
  void textThatIsNotJsonIsUnreadable() {
    assertInstanceOf(JournalRead.Unreadable.class, JournalFile.read("not a journal"));
  }

  private static String journalWithoutSchemaVersion() {
    return """
    {"chunks": [], "structures": [], "deaths": [], "portal_trips": [], "containers": []}
    """;
  }

  private static Journal load(String text) {
    return assertInstanceOf(JournalRead.Loaded.class, JournalFile.read(text)).journal();
  }

  private static Journal sampleJournal() {
    final var book =
        new StoredItem(
            "minecraft:enchanted_book",
            1,
            List.of(),
            List.of(new EnchantmentLevel("minecraft:mending", 1)),
            0,
            Optional.empty(),
            List.of());
    final var sword =
        new StoredItem(
            "minecraft:diamond_sword",
            1,
            List.of(
                new EnchantmentLevel("minecraft:sharpness", 5),
                new EnchantmentLevel("minecraft:unbreaking", 3)),
            List.of(),
            3,
            Optional.of("Old Faithful"),
            List.of());
    final var shulkerBox =
        new StoredItem(
            "minecraft:shulker_box", 1, List.of(), List.of(), 0, Optional.empty(), List.of(book));
    final var journal = new Journal();
    journal.addChunk(
        new ChunkVisit(OVERWORLD, -3, 7, List.of("minecraft:plains", "minecraft:river")));
    journal.addChunk(new ChunkVisit(NETHER, 0, 0, List.of("minecraft:nether_wastes")));
    journal.addStructure(
        new StructureSighting(
            "minecraft:village_plains",
            OVERWORLD,
            -4,
            6,
            new BlockBox(-80, 60, 90, -20, 80, 150),
            TIME));
    journal.addDeath(new Death(new Place(NETHER, 10, 31, -5), TIME));
    journal.addPortalTrip(
        new PortalTrip(new Place(OVERWORLD, 80, 64, 8), new Place(NETHER, 10, 64, 1)));
    journal.putContainer(
        new ContainerContents(
            ContainerPlaces.doubleChest(new Place(OVERWORLD, 1, 64, 2), 1, 0),
            Optional.of("minecraft:chest"),
            List.of(sword, shulkerBox)));
    journal.putContainer(new ContainerContents(List.of(), Optional.empty(), List.of(book)));
    journal.putEnderChest(List.of(book));
    return journal;
  }
}
