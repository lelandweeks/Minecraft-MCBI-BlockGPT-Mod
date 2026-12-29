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
  void aContainerFromAnOlderJournalIsThePlayersOnceTheyPlaceItOrPutAnItemIn() {
    final List<Place> chest = List.of(LEFT_HALF, RIGHT_HALF);
    final var journal = new Journal();
    journal.apply(
        new WorldRecord(
            EARLIER,
            "computer-1",
            new WorldInfo(
                "play.example.org", WorldKind.SERVER, "Server", "26.4", Optional.empty())));
    journal.apply(new ContainerContents(EARLIER, chest, CHEST, List.of()));

    assertFalse(journal.hasPlayerSign(chest));
    assertEquals(List.of(), journal.playersContainers());

    assertTrue(journal.apply(new ContainerFilled(LATER, chest)));
    assertFalse(journal.apply(new ContainerFilled(LATER, chest)));
    assertTrue(journal.hasPlayerSign(chest));
    assertEquals(journal.containers(), journal.playersContainers());
  }

  @Test
  void breakingOneHalfOfADoubleChestKeepsTheSignOfTheOther() {
    final var journal = new Journal();
    journal.apply(placed(EARLIER, LEFT_HALF, Optional.empty()));
    journal.apply(placed(EARLIER, RIGHT_HALF, Optional.of(LEFT_HALF)));

    journal.apply(new ContainerGone(LATER, List.of(LEFT_HALF, RIGHT_HALF)));
    assertTrue(journal.apply(new ContainerGone(LATER, List.of(LEFT_HALF))));

    assertFalse(journal.hasPlayerSign(List.of(LEFT_HALF)));
    assertTrue(journal.hasPlayerSign(List.of(RIGHT_HALF)));
    assertEquals(List.of(List.of(RIGHT_HALF)), journal.containerPlaces());
  }

  @Test
  void aPlacedContainerCountsBeforeItIsOpenedAndOnlyOnceAfter() {
    final var journal = new Journal();
    journal.apply(placed(EARLIER, LEFT_HALF, Optional.empty()));

    assertEquals(
        List.of(new ContainerContents(EARLIER, List.of(LEFT_HALF), CHEST, List.of())),
        journal.playersContainers());

    journal.apply(contents(LATER, List.of(LEFT_HALF), "dirt"));
    assertEquals(journal.containers(), journal.playersContainers());

    journal.apply(new ContainerGone(LATER, List.of(LEFT_HALF)));
    assertEquals(List.of(), journal.playersContainers());
  }

  @Test
  void anUnopenedDoubleChestIsOneContainerUntilAHalfIsBroken() {
    final var journal = new Journal();
    journal.apply(placed(EARLIER, LEFT_HALF, Optional.empty()));
    journal.apply(placed(LATER, RIGHT_HALF, Optional.of(LEFT_HALF)));

    assertEquals(
        List.of(List.of(RIGHT_HALF, LEFT_HALF)),
        journal.playersContainers().stream().map(ContainerContents::places).toList());

    journal.apply(new ContainerGone(LATER, List.of(LEFT_HALF)));
    assertEquals(
        List.of(List.of(RIGHT_HALF)),
        journal.playersContainers().stream().map(ContainerContents::places).toList());
  }

  @Test
  void aContainerPlacedWhereAnotherStoodReplacesWhatWasKnownThere() {
    final var journal = new Journal();
    journal.apply(contents(EARLIER, List.of(LEFT_HALF), "diamond"));
    final var barrel = new ContainerPlaced(LATER, LEFT_HALF, Optional.empty(), "minecraft:barrel");

    journal.apply(barrel);

    assertEquals(List.of(barrel.unopened()), journal.playersContainers());
  }

  @Test
  void aContainerPlacedWhereTheOtherHalfStoodLeavesTheChestBesideItCounted() {
    final var journal = new Journal();
    journal.apply(placed(EARLIER, RIGHT_HALF, Optional.of(LEFT_HALF)));

    journal.apply(placed(LATER, LEFT_HALF, Optional.empty()));

    assertEquals(2, journal.playersContainers().size());
  }

  private static ContainerPlaced placed(Instant time, Place place, Optional<Place> otherHalf) {
    return new ContainerPlaced(time, place, otherHalf, CHEST);
  }

  @Test
  void eachOpeningOfAVillagersTradesIsLoggedAndTheNewestIsKept() {
    final var journal = new Journal();
    final VillagerTrades newer = trades(LATER, 2);

    assertTrue(journal.apply(newer));
    assertTrue(journal.apply(trades(EARLIER, 1)));

    assertEquals(List.of(newer), journal.villagerTrades());
  }

  @Test
  void theNewestLineOfAVillagerSaysWhereItIs() {
    final var seen = new VillagerSeen(EARLIER, "villager-1", RIGHT_HALF);
    final var gone = new VillagerGone(EARLIER, "villager-1");

    final var journal = new Journal();
    journal.apply(trades(EARLIER, 1));
    journal.apply(seen);
    assertEquals(List.of(new KnownVillager(trades(EARLIER, 1), RIGHT_HALF)), journal.villagers());

    journal.apply(gone);
    assertEquals(List.of(), journal.villagers());

    journal.apply(trades(LATER, 2));
    assertEquals(List.of(new KnownVillager(trades(LATER, 2), LEFT_HALF)), journal.villagers());
  }

  @Test
  void anOlderLineFromAnotherComputerDoesNotReplaceANewerOne() {
    final var journal = new Journal();
    journal.apply(trades(EARLIER, 1));
    journal.apply(new VillagerGone(LATER, "villager-1"));

    journal.apply(new VillagerSeen(EARLIER, "villager-1", RIGHT_HALF));

    assertEquals(List.of(), journal.villagers());
  }

  @Test
  void theLatestStarLineOfAPlaceIsKeptAndOnATieTheLaterInTheLog() {
    final var journal = new Journal();
    final var takenAway = new PortalStar(LATER, LEFT_HALF, false);
    assertTrue(journal.apply(new PortalStar(LATER, LEFT_HALF, true)));
    assertTrue(journal.apply(takenAway));
    assertTrue(journal.apply(new PortalStar(EARLIER, LEFT_HALF, true)));

    assertEquals(List.of(takenAway), journal.portalStars());
  }

  private static VillagerTrades trades(Instant time, int level) {
    return new VillagerTrades(time, "villager-1", "minecraft:cleric", level, LEFT_HALF, List.of());
  }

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
    journal.apply(EnderChestContents.recorded(EARLIER, List.of(item("stone"))));

    assertTrue(journal.apply(EnderChestContents.recorded(LATER, List.of())));

    assertEquals(Optional.of(EnderChestContents.recorded(LATER, List.of())), journal.enderChest());
    assertEquals(0, journal.counts().containers());
    // Naming favorite places reads these.
    assertEquals(List.of(), journal.playersContainers());
  }

  @Test
  void anUnchangedEnderChestIsRecordedAgainOnALaterDay() {
    final Instant evening = Instant.parse("2026-12-13T23:59:00Z");
    final Instant midnight = Instant.parse("2026-12-14T00:00:00Z");
    final List<StoredItem> items = List.of(item("stone"));
    final var journal = new Journal();
    journal.apply(EnderChestContents.recorded(Instant.parse("2026-12-13T00:00:00Z"), items));

    assertFalse(journal.apply(EnderChestContents.recorded(evening, items)));
    assertTrue(journal.apply(EnderChestContents.recorded(midnight, items)));

    assertEquals(Optional.of(EnderChestContents.recorded(midnight, items)), journal.enderChest());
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
