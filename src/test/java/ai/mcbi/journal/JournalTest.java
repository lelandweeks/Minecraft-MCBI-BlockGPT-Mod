package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class JournalTest {
  private static final Instant EARLIER = Instant.parse("2026-12-13T10:00:00Z");
  private static final Instant LATER = Instant.parse("2026-12-13T11:00:00Z");
  private static final String CHEST = "minecraft:chest";
  private static final Place LEFT_HALF = new Place("minecraft:overworld", 1, 64, 2);
  private static final Place RIGHT_HALF = new Place("minecraft:overworld", 2, 64, 2);

  @Test
  void anEndCityWithoutShipInformationTakesItFromItsNextSighting() {
    final var journal = new Journal();
    journal.apply(endCity(EARLIER, Optional.empty()));

    assertFalse(journal.apply(endCity(LATER, Optional.empty())));
    assertTrue(journal.apply(endCity(LATER, Optional.of(true))));

    assertEquals(List.of(endCity(EARLIER, Optional.of(true))), journal.structures());
  }

  @Test
  void anEndCityWithShipInformationIsNotRecordedAgain() {
    final var journal = new Journal();
    journal.apply(endCity(EARLIER, Optional.of(false)));

    assertFalse(journal.apply(endCity(LATER, Optional.of(true))));
    assertFalse(journal.apply(endCity(LATER, Optional.empty())));

    assertEquals(List.of(endCity(EARLIER, Optional.of(false))), journal.structures());
  }

  @Test
  void aStructureLocatedAgainAtTheSamePositionKeepsItsFirstRecord() {
    final var journal = new Journal();
    final var first =
        new LocatedStructure(
            EARLIER, "minecraft:mansion", "minecraft:overworld", 16, 32, LocateSource.LOCATE);
    journal.apply(first);

    assertFalse(
        journal.apply(
            new LocatedStructure(
                LATER, "minecraft:mansion", "minecraft:overworld", 16, 32, LocateSource.MAP)));
    assertTrue(
        journal.apply(
            new LocatedStructure(
                LATER, "minecraft:mansion", "minecraft:overworld", 48, 32, LocateSource.MAP)));

    assertEquals(2, journal.counts().locatedStructures());
    assertEquals(first, journal.locatedStructures().getFirst());
  }

  @Test
  void reopeningAContainerReplacesItsRecord() {
    final var journal = new Journal();
    journal.apply(contents(EARLIER, List.of(LEFT_HALF), "stone"));

    journal.apply(contents(LATER, List.of(LEFT_HALF), "dirt"));

    assertEquals(List.of(contents(LATER, List.of(LEFT_HALF), "dirt")), journal.containers());
  }

  @Test
  void joiningAChestReplacesTheSingleChestRecord() {
    final var journal = new Journal();
    journal.apply(contents(EARLIER, List.of(LEFT_HALF), "stone"));

    journal.apply(contents(LATER, List.of(LEFT_HALF, RIGHT_HALF), "dirt"));

    assertEquals(
        List.of(contents(LATER, List.of(LEFT_HALF, RIGHT_HALF), "dirt")), journal.containers());
  }

  @Test
  void containersAtDifferentPlacesAreKeptApart() {
    final var journal = new Journal();
    journal.apply(contents(EARLIER, List.of(LEFT_HALF), "stone"));

    journal.apply(contents(EARLIER, List.of(new Place("minecraft:the_nether", 1, 64, 2)), "stone"));

    assertEquals(2, journal.containers().size());
  }

  @Test
  void aGoneContainerIsRemovedByEitherHalf() {
    final var journal = new Journal();
    journal.apply(contents(EARLIER, List.of(LEFT_HALF, RIGHT_HALF), "stone"));

    assertTrue(journal.apply(new ContainerGone(LATER, List.of(RIGHT_HALF))));

    assertEquals(List.of(), journal.containers());
    assertFalse(journal.apply(new ContainerGone(LATER, List.of(RIGHT_HALF))));
  }

  @Test
  void unchangedContentsChangeNothing() {
    final var journal = new Journal();
    journal.apply(contents(EARLIER, List.of(LEFT_HALF), "stone"));

    assertFalse(journal.apply(contents(LATER, List.of(LEFT_HALF), "stone")));
    assertEquals(EARLIER, journal.containers().getFirst().time());
  }

  @Test
  void aChunkKeepsItsFirstLoad() {
    final var journal = new Journal();
    journal.apply(chunk(EARLIER));

    assertFalse(journal.apply(chunk(LATER)));
    assertEquals(List.of(chunk(EARLIER)), journal.chunks());
  }

  @Test
  void theEnderChestIsOneRecordAndNotCountedAsAContainer() {
    final var journal = new Journal();
    journal.apply(new EnderChestContents(EARLIER, List.of(item("stone"))));

    assertTrue(journal.apply(new EnderChestContents(LATER, List.of())));

    assertEquals(Optional.of(new EnderChestContents(LATER, List.of())), journal.enderChest());
    assertEquals(0, journal.counts().containers());
  }

  private static ChunkLoaded chunk(Instant time) {
    return new ChunkLoaded(time, "minecraft:overworld", 0, 0, List.of("minecraft:plains"));
  }

  private static ContainerContents contents(Instant time, List<Place> places, String itemName) {
    return new ContainerContents(time, places, CHEST, List.of(item(itemName)));
  }

  private static StoredItem item(String name) {
    return new StoredItem("{\"id\":\"minecraft:" + name + "\",\"count\":1}");
  }

  private static StructureSighting endCity(Instant time, Optional<Boolean> hasShip) {
    return new StructureSighting(
        time,
        "minecraft:end_city",
        "minecraft:the_end",
        5,
        5,
        new BlockBox(80, 40, 80, 120, 120, 120),
        hasShip);
  }
}
