package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ai.mcbi.places.PlaceKind;
import ai.mcbi.places.PlaceName;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class JournalFileTest {
  private static final String OVERWORLD = "minecraft:overworld";
  private static final String NETHER = "minecraft:the_nether";
  private static final String END = "minecraft:the_end";
  private static final Instant TIME = Instant.parse("2026-12-13T10:15:30Z");
  private static final Instant LATER = Instant.parse("2026-12-13T11:15:30Z");
  private static final WorldRecord SAVE_RECORD =
      new WorldRecord(
          TIME,
          "computer-1",
          new WorldInfo(
              "0b1ad6f8-5f0e-4d0c-8a3e-3f6d1d6f2a11",
              WorldKind.SINGLE_PLAYER,
              "New World",
              "26.4.1",
              Optional.of(-9223372036854775807L)));
  private static final VillagerTrades TRADES =
      new VillagerTrades(
          TIME,
          "5c1f8f0e-9a1c-4f55-8f0b-8f1f5a3f7c11",
          "minecraft:librarian",
          2,
          new Place(OVERWORLD, 1, 64, 2),
          List.of(
              new TradeOffer(
                  List.of(
                      new TradeItem("minecraft:emerald", 12), new TradeItem("minecraft:book", 1)),
                  new TradeItem("minecraft:enchanted_book", 1),
                  List.of(new TradeEnchantment("minecraft:mending", 1)),
                  12,
                  12,
                  true)));
  private static final int DATA_VERSION = 200;
  private static final int OLDER_DATA_VERSION = 100;
  private static final ItemVersions ITEMS = new MarkingItemVersions();

  @Test
  void aWorldRecordAndATrailPointAreWrittenAsTheDocumentedLines() {
    assertEquals(
        "{\"schema_version\":6,\"data_version\":200,\"type\":\"world\","
            + "\"time\":\"2026-12-13T10:15:30Z\","
            + "\"world_id\":\"0b1ad6f8-5f0e-4d0c-8a3e-3f6d1d6f2a11\",\"name\":\"New World\","
            + "\"kind\":\"single_player\",\"game_version\":\"26.4.1\","
            + "\"seed\":\"-9223372036854775807\",\"device_id\":\"computer-1\"}",
        JournalFile.eventLine(SAVE_RECORD, DATA_VERSION));
    assertEquals(
        "{\"schema_version\":6,\"data_version\":200,\"type\":\"trail\","
            + "\"time\":\"2026-12-13T10:15:30Z\",\"place\":{\"dimension\":\"minecraft:overworld\","
            + "\"x\":1,\"y\":64,\"z\":2}}",
        JournalFile.eventLine(new TrailPoint(TIME, new Place(OVERWORLD, 1, 64, 2)), DATA_VERSION));
  }

  @Test
  void sessionsTradesAndContainerSignsAreWrittenAsTheDocumentedLines() {
    final String start = "{\"schema_version\":6,\"data_version\":200,\"type\":";
    final String time = "\"time\":\"2026-12-13T10:15:30Z\"";
    final String place = "{\"dimension\":\"minecraft:overworld\",\"x\":1,\"y\":64,\"z\":2}";

    assertEquals(start + "\"session_start\"," + time + "}", line(new SessionStart(TIME)));
    assertEquals(
        start + "\"session_end\"," + time + ",\"paused_seconds\":95}",
        line(new SessionEnd(TIME, 95)));
    assertEquals(
        start
            + "\"villager_trades\","
            + time
            + ",\"villager_id\":\"5c1f8f0e-9a1c-4f55-8f0b-8f1f5a3f7c11\","
            + "\"profession\":\"minecraft:librarian\",\"level\":2,\"place\":"
            + place
            + ",\"offers\":[{\"costs\":[{\"id\":\"minecraft:emerald\",\"count\":12},"
            + "{\"id\":\"minecraft:book\",\"count\":1}],"
            + "\"gives\":{\"id\":\"minecraft:enchanted_book\",\"count\":1},"
            + "\"enchantments\":[{\"id\":\"minecraft:mending\",\"level\":1}],"
            + "\"uses\":12,\"max_uses\":12,\"sold_out\":true}]}",
        line(TRADES));
    assertEquals(
        start
            + "\"villager_seen\","
            + time
            + ",\"villager_id\":\"5c1f8f0e-9a1c-4f55-8f0b-8f1f5a3f7c11\",\"place\":"
            + place
            + "}",
        line(
            new VillagerSeen(
                TIME, "5c1f8f0e-9a1c-4f55-8f0b-8f1f5a3f7c11", new Place(OVERWORLD, 1, 64, 2))));
    assertEquals(
        start
            + "\"villager_gone\","
            + time
            + ",\"villager_id\":\"5c1f8f0e-9a1c-4f55-8f0b-8f1f5a3f7c11\"}",
        line(new VillagerGone(TIME, "5c1f8f0e-9a1c-4f55-8f0b-8f1f5a3f7c11")));
    assertEquals(
        start + "\"portal_star\"," + time + ",\"place\":" + place + ",\"starred\":true}",
        line(new PortalStar(TIME, new Place(OVERWORLD, 1, 64, 2), true)));
    assertEquals(
        start
            + "\"container_placed\","
            + time
            + ",\"place\":"
            + place
            + ",\"other_half\":"
            + place
            + ",\"block\":\"minecraft:chest\"}",
        line(
            new ContainerPlaced(
                TIME,
                new Place(OVERWORLD, 1, 64, 2),
                Optional.of(new Place(OVERWORLD, 1, 64, 2)),
                "minecraft:chest")));
    assertEquals(
        start + "\"container_filled\"," + time + ",\"places\":[" + place + "]}",
        line(new ContainerFilled(TIME, List.of(new Place(OVERWORLD, 1, 64, 2)))));
  }

  @Test
  void aSchemaVersion5JournalReadsAndCannotHoldTheNewLines() {
    final List<JournalEvent> older =
        sampleEvents().stream().filter(event -> !isNewInVersion6(event)).toList();
    final List<String> lines = new ArrayList<>();
    lines(older).forEach(line -> lines.add(asVersion5(line)));
    final String state =
        JournalFile.state(applied(older), older.size(), DATA_VERSION)
            .replace("\"schema_version\": 6", "\"schema_version\": 5")
            .replace("\"villager_trades\"", "\"unused_1\"")
            .replace("\"villager_sightings\"", "\"unused_4\"")
            .replace("\"placed_containers\"", "\"unused_2\"")
            .replace("\"filled_containers\"", "\"unused_3\"");

    assertSameJournal(applied(older), loaded(JournalFile.read(Optional.empty(), lines, ITEMS)));
    assertSameJournal(applied(older), loaded(JournalFile.read(Optional.of(state), lines, ITEMS)));
    lines.add(asVersion5(line(TRADES)));
    assertInstanceOf(
        JournalRead.Unreadable.class, JournalFile.read(Optional.empty(), lines, ITEMS));
  }

  @Test
  void aJournalWithNoSessionEndAfterACrashStillOpens() {
    final List<JournalEvent> events =
        List.of(new SessionStart(TIME), TRADES, new SessionStart(LATER), new SessionEnd(LATER, 0));

    assertSameJournal(
        applied(events), loaded(JournalFile.read(Optional.empty(), lines(events), ITEMS)));
  }

  @Test
  void aVersion4JournalGetsItsWorldRecordAfterItsOwnLines() {
    final List<JournalEvent> older = version2Events();
    final List<String> lines = new ArrayList<>();
    for (String line : lines(older)) {
      lines.add(line.replace("\"schema_version\":6", "\"schema_version\":4"));
    }
    assertEquals(
        Optional.empty(), loaded(JournalFile.read(Optional.empty(), lines, ITEMS)).world());
    lines.add(JournalFile.eventLine(SAVE_RECORD, DATA_VERSION));

    final Journal read = loaded(JournalFile.read(Optional.empty(), lines, ITEMS));

    assertEquals(Optional.of(SAVE_RECORD), read.world());
    assertEquals(applied(older).chunks(), read.chunks());
  }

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
        EnderChestContents.recorded(TIME, List.of(new StoredItem("{\"id\":\"minecraft:stone\"}")));

    final Journal read =
        loaded(
            JournalFile.read(
                Optional.empty(),
                List.of(JournalFile.eventLine(event, OLDER_DATA_VERSION)),
                ITEMS));

    assertEquals(
        Optional.of(List.of(new StoredItem("{\"id\":\"minecraft:stone\",\"upgraded_from\":100}"))),
        read.enderChest().orElseThrow().gameItems());
  }

  @Test
  void anEnderChestFromAnotherComputerIsNeverReadAsGameItems() {
    final var sword =
        new SentItem(
            "minecraft:diamond_sword",
            1,
            List.of(new TradeEnchantment("minecraft:sharpness", 5)),
            Optional.empty(),
            List.of());
    final var box =
        new SentItem("minecraft:shulker_box", 1, List.of(), Optional.empty(), List.of(sword));
    final var received = EnderChestContents.received(TIME, List.of(box));
    final String line =
        JournalFile.mergedLine(new DeviceEvent("computer-2", received), OLDER_DATA_VERSION);

    final Journal fromLog = loaded(JournalFile.read(Optional.empty(), List.of(line), ITEMS));
    final String state = JournalFile.state(fromLog, 1, OLDER_DATA_VERSION);
    final Journal fromState = loaded(JournalFile.read(Optional.of(state), List.of(line), ITEMS));

    assertTrue(line.contains("\"schema_version\":6"), line);
    assertEquals(Optional.of(received), fromLog.enderChest());
    assertEquals(Optional.of(received), fromState.enderChest());
  }

  // 0.2.0 leaves the fields it does not know out of the state, and the log keeps them. It never
  // read the lines its state reflects again, so a broken one among them must not matter.
  @Test
  void anEnderChestInAStateFrom020IsReadFromTheLogAgain() {
    final var potion =
        new SentItem("minecraft:potion", 1, List.of(), Optional.of("minecraft:healing"), List.of());
    final var received = EnderChestContents.received(LATER, List.of(potion));
    final var recorded =
        EnderChestContents.recorded(TIME, List.of(new StoredItem("{\"id\":\"minecraft:stone\"}")));
    final List<String> lines =
        List.of(
            "",
            JournalFile.eventLine(recorded, DATA_VERSION),
            JournalFile.mergedLine(new DeviceEvent("computer-2", received), DATA_VERSION));
    final JsonObject state =
        JsonParser.parseString(
                JournalFile.state(applied(List.of(received)), lines.size(), DATA_VERSION))
            .getAsJsonObject();
    state.getAsJsonObject("ender_chest").remove("complete");

    final Journal read = loaded(JournalFile.read(Optional.of(state.toString()), lines, ITEMS));

    assertEquals(Optional.of(received), read.enderChest());
  }

  @Test
  void villagerLinesAStateFrom020LeavesOutAreReadFromTheLogAgain() {
    final var seen = new VillagerSeen(TIME, TRADES.villagerId(), new Place(OVERWORLD, 40, 64, 2));
    final var gone = new VillagerGone(LATER, TRADES.villagerId());
    final List<JournalEvent> events = List.of(TRADES, seen, gone);
    final JsonObject state =
        JsonParser.parseString(JournalFile.state(applied(events), events.size(), DATA_VERSION))
            .getAsJsonObject();
    state.remove("villager_sightings");

    final Journal read =
        loaded(JournalFile.read(Optional.of(state.toString()), lines(events), ITEMS));

    assertSameJournal(applied(events), read);
  }

  @Test
  void portalStarsAStateFrom020LeavesOutAreReadFromTheLogAgain() {
    final var place = new Place(OVERWORLD, 104, 64, -212);
    final List<JournalEvent> events =
        List.of(new PortalStar(TIME, place, true), new PortalStar(LATER, place, false));
    final JsonObject state =
        JsonParser.parseString(JournalFile.state(applied(events), events.size(), DATA_VERSION))
            .getAsJsonObject();
    state.remove("portal_stars");

    final Journal read =
        loaded(JournalFile.read(Optional.of(state.toString()), lines(events), ITEMS));

    assertEquals(List.of(new PortalStar(LATER, place, false)), read.portalStars());
  }

  @Test
  void aVillagerOrItemIdTheGameCannotReadIsRefused() {
    for (String broken :
        List.of(
            line(TRADES).replace(TRADES.villagerId(), "villager-1"),
            line(new VillagerGone(TIME, "villager-1")),
            line(TRADES).replace("minecraft:book", "Book"))) {
      assertInstanceOf(
          JournalRead.Unreadable.class,
          JournalFile.read(Optional.empty(), List.of(broken), ITEMS),
          broken);
    }
  }

  @Test
  void eventFromANewerSchemaStopsTheRead() {
    final String line =
        JournalFile.eventLine(sampleEvents().getFirst(), DATA_VERSION)
            .replace("\"schema_version\":6", "\"schema_version\":7");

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
    final List<JournalEvent> version2Events = version2Events();
    final List<String> version2Lines =
        lines(version2Events).stream()
            .map(line -> line.replace("\"schema_version\":6", "\"schema_version\":2"))
            .toList();
    final String version2State =
        JournalFile.state(applied(version2Events.subList(0, 3)), 3, DATA_VERSION)
            .replace("\"schema_version\": 6", "\"schema_version\": 2")
            .replace("\"chunk_seconds\": []", "\"chunk_seconds_unused\": []");

    final JournalRead read = JournalFile.read(Optional.of(version2State), version2Lines, ITEMS);

    assertSameJournal(applied(version2Events), loaded(read));
    assertEquals(3, ((JournalRead.Loaded) read).eventCount());
  }

  @Test
  void aSchemaVersion2LogContinuedAtThisVersionKeepsEverything() {
    final List<JournalEvent> older = version2Events();
    final List<JournalEvent> newer =
        sampleEvents().stream().filter(JournalFileTest::isNewerThanVersion2).toList();
    final List<String> lines = new ArrayList<>();
    for (String line : lines(older)) {
      lines.add(line.replace("\"schema_version\":6", "\"schema_version\":2"));
    }
    lines.addAll(lines(newer));
    final List<JournalEvent> events = new ArrayList<>(older);
    events.addAll(newer);

    final Journal read = loaded(JournalFile.read(Optional.empty(), lines, ITEMS));
    final String state = JournalFile.state(read, lines.size(), DATA_VERSION);

    assertSameJournal(applied(events), read);
    assertSameJournal(applied(events), loaded(JournalFile.read(Optional.of(state), lines, ITEMS)));
  }

  @Test
  void chunkTimeInASchemaVersion2LineMakesTheJournalUnreadable() {
    final String line =
        JournalFile.eventLine(sampleEvents().getLast(), DATA_VERSION)
            .replace("\"schema_version\":6", "\"schema_version\":2");

    assertInstanceOf(
        JournalRead.Unreadable.class, JournalFile.read(Optional.empty(), List.of(line), ITEMS));
  }

  @Test
  void aLocatedStructureIsWrittenAsTheDocumentedLine() {
    final var located =
        new LocatedStructure(TIME, "#minecraft:village", OVERWORLD, 320, -48, LocateSource.LOCATE);

    assertEquals(
        "{\"schema_version\":6,\"data_version\":200,\"type\":\"structure_located\","
            + "\"time\":\"2026-12-13T10:15:30Z\",\"id\":\"#minecraft:village\","
            + "\"dimension\":\"minecraft:overworld\",\"x\":320,\"z\":-48,"
            + "\"source\":\"locate\"}",
        JournalFile.eventLine(located, DATA_VERSION));
  }

  @Test
  void aSchemaVersion4StateReadsWithNoLocatedStructures() {
    final List<JournalEvent> events = List.of(endCity(5, Optional.of(true)));
    final String state =
        JournalFile.state(applied(events), 1, DATA_VERSION)
            .replace("\"schema_version\": 6", "\"schema_version\": 4")
            .replace("\"located_structures\": [],", "");

    final JournalRead read = JournalFile.read(Optional.of(state), lines(events), ITEMS);

    assertSameJournal(applied(events), loaded(read));
    assertEquals(1, ((JournalRead.Loaded) read).eventCount());
  }

  @Test
  void aLocatedStructureInASchemaVersion4LineMakesTheJournalUnreadable() {
    final var located =
        new LocatedStructure(TIME, "minecraft:mansion", OVERWORLD, 0, 0, LocateSource.MAP);
    final String line =
        JournalFile.eventLine(located, DATA_VERSION)
            .replace("\"schema_version\":6", "\"schema_version\":4");

    assertInstanceOf(
        JournalRead.Unreadable.class, JournalFile.read(Optional.empty(), List.of(line), ITEMS));
  }

  @Test
  void whetherAnEndCityHasAShipIsWrittenAndReadBack() {
    final StructureSighting ship = endCity(5, Optional.of(true));
    final StructureSighting city = endCity(9, Optional.of(false));
    final List<JournalEvent> events = List.of(ship, city);

    final String shipLine = JournalFile.eventLine(ship, DATA_VERSION);
    final Journal fromLog = loaded(JournalFile.read(Optional.empty(), lines(events), ITEMS));
    final String state = JournalFile.state(fromLog, events.size(), DATA_VERSION);
    final Journal fromState = loaded(JournalFile.read(Optional.of(state), List.of(), ITEMS));

    assertTrue(shipLine.contains("\"has_ship\":true"), shipLine);
    assertEquals(List.of(ship, city), fromLog.structures());
    assertEquals(List.of(ship, city), fromState.structures());
  }

  @Test
  void anEndCityFromASchemaVersion3JournalHasNoShipInformation() {
    final StructureSighting city = endCity(5, Optional.empty());
    final String line =
        JournalFile.eventLine(city, DATA_VERSION)
            .replace("\"schema_version\":6", "\"schema_version\":3");
    final String state =
        JournalFile.state(applied(List.of(city)), 1, DATA_VERSION)
            .replace("\"schema_version\": 6", "\"schema_version\": 3");

    assertEquals(
        List.of(city),
        loaded(JournalFile.read(Optional.empty(), List.of(line), ITEMS)).structures());
    assertEquals(
        List.of(city),
        loaded(JournalFile.read(Optional.of(state), List.of(line), ITEMS)).structures());
  }

  @Test
  void anEndCityRecordedAgainWithItsShipKeepsTheTimeItWasFirstSeen() {
    final StructureSighting withoutShip = endCity(5, Optional.empty());
    final var withShip =
        new StructureSighting(
            LATER,
            withoutShip.id(),
            withoutShip.dimension(),
            withoutShip.startChunkX(),
            withoutShip.startChunkZ(),
            withoutShip.box(),
            Optional.of(true));
    final List<String> lines =
        List.of(
            JournalFile.eventLine(withoutShip, DATA_VERSION)
                .replace("\"schema_version\":6", "\"schema_version\":3"),
            JournalFile.eventLine(withShip, DATA_VERSION));

    final Journal read = loaded(JournalFile.read(Optional.empty(), lines, ITEMS));

    assertEquals(List.of(endCity(5, Optional.of(true))), read.structures());
  }

  @Test
  void endStructuresAreRecordedInAJournalStartedAtVersion2OrVersion4() {
    final var overworldChunk = new ChunkLoaded(TIME, OVERWORLD, 0, 0, List.of("minecraft:plains"));
    final var endChunk = new ChunkLoaded(TIME, END, 63, -18, List.of("minecraft:end_highlands"));
    final StructureSighting city = endCity(63, Optional.of(true));
    final String startedAtVersion2 =
        JournalFile.eventLine(overworldChunk, DATA_VERSION)
            .replace("\"schema_version\":6", "\"schema_version\":2");
    final String startedAtVersion4 =
        JournalFile.eventLine(overworldChunk, DATA_VERSION)
            .replace("\"schema_version\":6", "\"schema_version\":4");

    for (String firstLine : List.of(startedAtVersion2, startedAtVersion4)) {
      final List<String> lines =
          List.of(
              firstLine,
              JournalFile.eventLine(endChunk, DATA_VERSION),
              JournalFile.eventLine(city, DATA_VERSION));
      final Journal fromLog = loaded(JournalFile.read(Optional.empty(), lines, ITEMS));
      final String state = JournalFile.state(fromLog, lines.size(), DATA_VERSION);
      final Journal fromState = loaded(JournalFile.read(Optional.of(state), lines, ITEMS));

      assertEquals(List.of(city), fromLog.structures(), firstLine);
      assertEquals(List.of(city), fromState.structures(), firstLine);
    }
  }

  @Test
  void hasShipInASchemaVersion3LineMakesTheJournalUnreadable() {
    final String line =
        JournalFile.eventLine(endCity(5, Optional.of(true)), DATA_VERSION)
            .replace("\"schema_version\":6", "\"schema_version\":3");

    assertInstanceOf(
        JournalRead.Unreadable.class, JournalFile.read(Optional.empty(), List.of(line), ITEMS));
  }

  @Test
  void hasShipOnAStructureOtherThanAnEndCityMakesTheJournalUnreadable() {
    final String line =
        JournalFile.eventLine(endCity(5, Optional.of(true)), DATA_VERSION)
            .replace("minecraft:end_city", "minecraft:fortress");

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
            new BlockBox(-80, 60, 90, -20, 80, 150),
            Optional.empty()),
        endCity(2, Optional.of(true)),
        new LocatedStructure(TIME, "#minecraft:village", OVERWORLD, 320, -48, LocateSource.LOCATE),
        new LocatedStructure(TIME, "minecraft:mansion", OVERWORLD, -8000, 16, LocateSource.MAP),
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
        EnderChestContents.recorded(TIME, List.of(book)),
        new ChunkTime(
            TIME,
            List.of(
                new ChunkSeconds(new ChunkPosition(OVERWORLD, -3, 7), 60),
                new ChunkSeconds(new ChunkPosition(NETHER, 0, 0), 30))),
        SAVE_RECORD,
        new TrailPoint(TIME, new Place(OVERWORLD, 1, 64, 2)),
        new NamedPlace(
            TIME, new ChunkPosition(OVERWORLD, -3, 7), new PlaceName("Main base", PlaceKind.BASE)),
        new SessionStart(TIME),
        TRADES,
        new ContainerPlaced(
            TIME, new Place(OVERWORLD, 5, 64, 5), Optional.empty(), "minecraft:hopper"),
        new ContainerContents(
            LATER, List.of(new Place(OVERWORLD, 5, 64, 5)), "minecraft:hopper", List.of(book)),
        new ContainerPlaced(
            LATER,
            new Place(OVERWORLD, 6, 64, 9),
            Optional.of(new Place(OVERWORLD, 7, 64, 9)),
            "minecraft:chest"),
        new ContainerFilled(TIME, doubleChest),
        new VillagerSeen(LATER, TRADES.villagerId(), new Place(OVERWORLD, 40, 64, 2)),
        new VillagerGone(LATER, "a0c4b1f2-3c55-4b39-9d53-6b1f8d1f2e44"),
        new PortalStar(TIME, new Place(OVERWORLD, 104, 64, -212), true),
        new SessionEnd(LATER, 95),
        new ChunkTime(TIME, List.of(new ChunkSeconds(new ChunkPosition(OVERWORLD, -3, 7), 80))));
  }

  // What a version 2 journal can hold.
  private static List<JournalEvent> version2Events() {
    return sampleEvents().stream().filter(event -> !isNewerThanVersion2(event)).toList();
  }

  private static boolean isNewerThanVersion2(JournalEvent event) {
    return event instanceof ChunkTime
        || event instanceof LocatedStructure
        || event instanceof WorldRecord
        || event instanceof TrailPoint
        || event instanceof NamedPlace
        || isNewInVersion6(event)
        || event instanceof StructureSighting sighting && sighting.hasShip().isPresent();
  }

  private static boolean isNewInVersion6(JournalEvent event) {
    return event instanceof SessionStart
        || event instanceof SessionEnd
        || event instanceof VillagerTrades
        || event instanceof VillagerSighting
        || event instanceof ContainerPlaced
        || event instanceof ContainerFilled
        || event instanceof PortalStar;
  }

  // startChunk is both chunk coordinates of the city's start.
  private static StructureSighting endCity(int startChunk, Optional<Boolean> hasShip) {
    final int corner = startChunk * 16;
    return new StructureSighting(
        TIME,
        "minecraft:end_city",
        END,
        startChunk,
        startChunk,
        new BlockBox(corner, 40, corner, corner + 40, 120, corner + 40),
        hasShip);
  }

  private static List<String> lines(List<JournalEvent> events) {
    return events.stream().map(event -> JournalFile.eventLine(event, DATA_VERSION)).toList();
  }

  private static String line(JournalEvent event) {
    return JournalFile.eventLine(event, DATA_VERSION);
  }

  private static String asVersion5(String line) {
    return line.replace("\"schema_version\":6", "\"schema_version\":5");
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
    assertEquals(expected.locatedStructures(), actual.locatedStructures());
    assertEquals(expected.deaths(), actual.deaths());
    assertEquals(expected.portalTrips(), actual.portalTrips());
    assertEquals(expected.containers(), actual.containers());
    assertEquals(expected.enderChest(), actual.enderChest());
    assertEquals(expected.chunkSeconds(), actual.chunkSeconds());
    assertEquals(expected.world(), actual.world());
    assertEquals(expected.namedPlaces(), actual.namedPlaces());
    assertEquals(expected.villagerTrades(), actual.villagerTrades());
    assertEquals(expected.villagerSightings(), actual.villagerSightings());
    assertEquals(expected.portalStars(), actual.portalStars());
    assertEquals(expected.placedContainers(), actual.placedContainers());
    assertEquals(expected.filledContainers(), actual.filledContainers());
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
