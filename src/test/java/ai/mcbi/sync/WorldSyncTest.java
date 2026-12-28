package ai.mcbi.sync;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ai.mcbi.account.AccountFile;
import ai.mcbi.account.AccountState;
import ai.mcbi.account.Credentials;
import ai.mcbi.account.SavedAccount;
import ai.mcbi.config.Config;
import ai.mcbi.config.ConfigFile;
import ai.mcbi.config.ConfigState;
import ai.mcbi.journal.ChunkLoaded;
import ai.mcbi.journal.ChunkPosition;
import ai.mcbi.journal.ChunkSeconds;
import ai.mcbi.journal.ChunkTime;
import ai.mcbi.journal.ContainerContents;
import ai.mcbi.journal.ContainerFilled;
import ai.mcbi.journal.ContainerPlaced;
import ai.mcbi.journal.Death;
import ai.mcbi.journal.DeviceEvent;
import ai.mcbi.journal.EnderChestContents;
import ai.mcbi.journal.HistoryNumber;
import ai.mcbi.journal.ItemVersions;
import ai.mcbi.journal.JournalEvent;
import ai.mcbi.journal.JournalFile;
import ai.mcbi.journal.JournalStore;
import ai.mcbi.journal.Place;
import ai.mcbi.journal.PortalStar;
import ai.mcbi.journal.SentItem;
import ai.mcbi.journal.SessionEnd;
import ai.mcbi.journal.SessionStart;
import ai.mcbi.journal.StoredItem;
import ai.mcbi.journal.TradeEnchantment;
import ai.mcbi.journal.TrailPoint;
import ai.mcbi.journal.VillagerGone;
import ai.mcbi.journal.VillagerSeen;
import ai.mcbi.journal.VillagerTrades;
import ai.mcbi.journal.WorldIds;
import ai.mcbi.journal.WorldInfo;
import ai.mcbi.journal.WorldKind;
import ai.mcbi.journal.WorldRecord;
import ai.mcbi.journal.WorldSource;
import ai.mcbi.journal.WorldToOpen;
import ai.mcbi.net.RecordingServer;
import ai.mcbi.net.TokenHeaders;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Each visit opens the world, records events and leaves it, with a new game each time. The sync
// sends when the world opens and when it closes.
class WorldSyncTest {
  private static final Instant TIME = Instant.parse("2026-12-13T10:15:30Z");
  private static final String OVERWORLD = "minecraft:overworld";
  private static final Place HOME = new Place(OVERWORLD, 1, 64, 2);
  private static final ChunkPosition HOME_CHUNK = new ChunkPosition(OVERWORLD, 0, 0);
  private static final String OTHER_DEVICE = "desktop-1";
  private static final Credentials LINK = new Credentials("token-1", "steve");
  private static final Optional<Credentials> LINKED = Optional.of(LINK);

  private static final StoredItem DIAMONDS =
      new StoredItem("{\"id\":\"minecraft:diamond\",\"count\":23}");
  private static final StoredItem NAMED_SWORD =
      new StoredItem(
          "{\"id\":\"minecraft:diamond_sword\",\"count\":1,\"components\":{"
              + "\"minecraft:custom_name\":\"Steve Smith\","
              + "\"minecraft:enchantments\":{\"minecraft:sharpness\":5}}}");
  private static final SentItem SENT_SWORD =
      new SentItem(
          "minecraft:diamond_sword",
          1,
          List.of(new TradeEnchantment("minecraft:sharpness", 5)),
          Optional.empty(),
          List.of());
  // Two ender chests a world backed up on 0.2.0 holds and never sent.
  private static final EnderChestContents OLDER_CHEST =
      EnderChestContents.recorded(TIME.minusSeconds(60), List.of(DIAMONDS));
  private static final EnderChestContents LATEST_CHEST =
      EnderChestContents.recorded(TIME, List.of(NAMED_SWORD));

  private static final String UNKNOWN_WORLD = "404 Not Found\n{\"error\":\"unknown-world\"}";
  private static final String NOTHING_NEW = "200 OK\n{\"events\":[],\"cursor\":\"c.1\"}";

  @TempDir Path folder;

  @Test
  void noRequestIsMadeWhenNotLinkedOrWithTheSwitchOff() throws Exception {
    final List<JournalEvent> events = List.of(death(), LATEST_CHEST);

    assertEquals(List.of(), visit(Optional.empty(), true, events, UNKNOWN_WORLD));
    assertEquals(List.of(), visit(Optional.empty(), false, events, UNKNOWN_WORLD));
    assertEquals(List.of(), visit(LINKED, false, events, UNKNOWN_WORLD));
  }

  @Test
  void theSwitchTurnedOffWhilePlayingStopsTheSync() throws Exception {
    try (var server = new RecordingServer(UNKNOWN_WORLD, confirmed(1), confirmed(2))) {
      final var game = new Game(server, LINKED, true);
      game.store.open(world());
      game.waitForSync();

      game.config.change(game.config.current().withWorldHistoryOn(false));
      game.store.record(death());
      game.quit();

      assertEquals(1, server.requests().size(), server.requests().toString());
    }
  }

  @Test
  void unlinkingWhilePlayingStopsTheSyncAndTurnsTheSwitchOff() throws Exception {
    try (var server = new RecordingServer(UNKNOWN_WORLD, confirmed(1), confirmed(2))) {
      final var game = new Game(server, LINKED, true);
      game.store.open(world());
      game.waitForSync();

      game.account.signOut();
      game.store.record(death());
      game.quit();

      assertEquals(1, server.requests().size(), server.requests().toString());
      assertFalse(game.config.current().isWorldHistoryOn());
    }
  }

  @Test
  void containersTheirSignsAndItemsAreNeverSent() throws Exception {
    final var sword = new StoredItem("{\"id\":\"minecraft:diamond_sword\",\"count\":1}");
    final List<JournalEvent> events =
        List.of(
            new ContainerContents(TIME, List.of(HOME), "minecraft:chest", List.of(sword)),
            new ContainerPlaced(TIME, HOME, Optional.empty(), "minecraft:chest"),
            new ContainerFilled(TIME, List.of(HOME)),
            death(),
            new TrailPoint(TIME, HOME),
            new SessionStart(TIME),
            new VillagerTrades(
                TIME,
                "5c1f8f0e-9a1c-4f55-8f0b-8f1f5a3f7c11",
                "minecraft:cleric",
                1,
                HOME,
                List.of()),
            new VillagerSeen(TIME, "5c1f8f0e-9a1c-4f55-8f0b-8f1f5a3f7c11", HOME),
            new VillagerGone(TIME, "5c1f8f0e-9a1c-4f55-8f0b-8f1f5a3f7c11"),
            new PortalStar(TIME, HOME, true),
            new SessionEnd(TIME, 5));

    final List<String> requests = visit(LINKED, true, events, UNKNOWN_WORLD, confirmed(7));

    assertEquals(2, requests.size());
    assertTrue(
        requests.getFirst().startsWith("GET /api/mod/worlds/play.example.com%3A25566/memory?"),
        requests.getFirst());
    final JsonObject body = body(requests.get(1));
    assertEquals(
        List.of(
            "death",
            "trail",
            "session_start",
            "villager_trades",
            "villager_seen",
            "villager_gone",
            "portal_star",
            "session_end"),
        types(body));
    assertEquals("play.example.com:25566", body.get("world_key").getAsString());
    assertEquals("server", body.get("kind").getAsString());
    assertEquals(0, body.get("from_event").getAsInt());
    assertFalse(body.has("seed"));
    assertFalse(requests.get(1).contains("diamond_sword"));
  }

  @Test
  void onlyWhatChangedSinceTheLastConfirmationIsSent() throws Exception {
    visit(LINKED, true, List.of(death(), death()), UNKNOWN_WORLD, confirmed(2));

    final List<String> requests =
        visit(LINKED, true, List.of(new TrailPoint(TIME, HOME)), NOTHING_NEW, confirmed(3));

    final JsonObject body = body(requests.getLast());
    assertEquals(2, body.get("from_event").getAsInt());
    assertEquals(List.of("trail"), types(body));
  }

  @Test
  void aFailedSendIsSentAgain() throws Exception {
    visit(LINKED, true, List.of(death()), UNKNOWN_WORLD, "502 Bad Gateway\n<html>");

    final List<String> requests = visit(LINKED, true, List.of(), UNKNOWN_WORLD, confirmed(1));

    assertEquals(0, body(requests.getLast()).get("from_event").getAsInt());
    assertEquals(List.of("death"), types(body(requests.getLast())));
  }

  @Test
  void aRestoredBackupSendsItsNewLinesAndGetsBackTheOnesItLost() throws Exception {
    visit(LINKED, true, List.of(death()), UNKNOWN_WORLD, confirmed(1));
    final var trail = new TrailPoint(TIME, HOME);
    final var lost = new Death(TIME.plusSeconds(60), HOME, Optional.empty(), Optional.empty());

    // The site holds an event this log never sent.
    visit(
        LINKED,
        true,
        List.of(trail),
        NOTHING_NEW,
        "409 Conflict\n{\"error\":\"out-of-order\",\"confirmed_event\":2}");
    final List<String> requests =
        visit(
            LINKED,
            true,
            List.of(),
            page("c.2", thisDevice(), death(), lost),
            NOTHING_NEW,
            confirmed(3));

    assertFalse(requests.getFirst().contains(thisDevice()), requests.getFirst());
    assertEquals(2, body(requests.getLast()).get("from_event").getAsInt());
    assertEquals(List.of("trail"), types(body(requests.getLast())));
    assertEquals(
        1, logLines().stream().filter(line -> line.contains(lost.time().toString())).count());
  }

  @Test
  void aDeletedJournalComesBackAndItsNewLinesAreSent() throws Exception {
    visit(LINKED, true, List.of(death()), UNKNOWN_WORLD, confirmed(1));
    for (String file : List.of(JournalStore.EVENTS_FILE, JournalStore.STATE_FILE, SyncFile.NAME)) {
      Files.delete(folder.resolve("journal").resolve(file));
    }

    final List<String> requests =
        visit(
            LINKED,
            true,
            List.of(new TrailPoint(TIME, HOME)),
            page("c.1", thisDevice(), death()),
            NOTHING_NEW,
            confirmed(2));

    assertEquals(1, body(requests.getLast()).get("from_event").getAsInt());
    assertEquals(List.of("trail"), types(body(requests.getLast())));
    assertEquals(1, logLines().stream().filter(line -> line.contains("\"death\"")).count());
  }

  @Test
  void aDeletedWorldStaysDeletedAfterLinkingAgain() throws Exception {
    visit(LINKED, true, List.of(death()), UNKNOWN_WORLD, confirmed(1));
    visit(LINKED, true, List.of(), UNKNOWN_WORLD);

    final var linkedAgain = Optional.of(new Credentials("token-2", "steve"));

    assertEquals(List.of(), visit(linkedAgain, true, List.of(death()), UNKNOWN_WORLD));
  }

  @Test
  void aWorldDeletedOnTheSiteIsNotSentAgain() throws Exception {
    visit(LINKED, true, List.of(death()), UNKNOWN_WORLD, confirmed(1));

    assertEquals(1, visit(LINKED, true, List.of(death()), UNKNOWN_WORLD, confirmed(2)).size());
    assertEquals(List.of(), visit(LINKED, true, List.of(death()), UNKNOWN_WORLD, confirmed(2)));
  }

  @Test
  void aNewHistorySyncsWhenTheOldOneWasDeleted() throws Exception {
    visit(LINKED, true, List.of(death()), UNKNOWN_WORLD, confirmed(1));
    visit(LINKED, true, List.of(), UNKNOWN_WORLD);

    try (var server = new RecordingServer(UNKNOWN_WORLD, confirmed(1))) {
      final var game = new Game(server, LINKED, true);
      game.store.open(world());
      game.store.open(history("journal-2", 2));
      game.waitForSync();
      game.store.record(death());
      game.quit();

      final List<String> requests = server.requests();
      assertEquals(2, requests.size(), requests.toString());
      assertTrue(requests.getFirst().contains("/play.example.com%3A25566%232/memory"));
      final JsonObject body = body(requests.getLast());
      assertEquals("play.example.com:25566#2", body.get("world_key").getAsString());
      assertEquals(List.of("death"), types(body));
    }
  }

  @Test
  void aWorldIsSyncedUntilItIsDeletedOnTheSite() throws Exception {
    visit(LINKED, true, List.of(death()), UNKNOWN_WORLD, confirmed(1));

    assertEquals(
        Optional.of(folder.resolve("journal")), syncedWorld(page("c.1", "other-computer")));
    assertEquals(Optional.empty(), syncedWorld(UNKNOWN_WORLD));
  }

  @Test
  void anotherAccountGetsTheWholeWorld() throws Exception {
    visit(LINKED, true, List.of(death()), UNKNOWN_WORLD, confirmed(1));

    final var other = Optional.of(new Credentials("token-2", "alex"));
    final List<String> requests = visit(other, true, List.of(), UNKNOWN_WORLD, confirmed(1));

    assertEquals(0, body(requests.getLast()).get("from_event").getAsInt());
    assertEquals(List.of("death"), types(body(requests.getLast())));
  }

  @Test
  void anotherComputersMemoryIsMergedOnceAndNeverSentBack() throws Exception {
    final var chunk = new ChunkLoaded(TIME, OVERWORLD, 0, 0, List.of("minecraft:plains"));
    final var time = new ChunkTime(TIME, List.of(new ChunkSeconds(HOME_CHUNK, 60)));
    final String page = page("c.1", OTHER_DEVICE, chunk, time, death());
    try (var server =
        new RecordingServer(page, NOTHING_NEW, confirmed(2), page, NOTHING_NEW, NOTHING_NEW)) {
      final var game = new Game(server, LINKED, true);
      game.store.open(world());
      game.waitForSync();
      game.store.record(chunk);
      game.store.record(new ChunkTime(TIME, List.of(new ChunkSeconds(HOME_CHUNK, 5))));

      assertEquals(65, game.secondsAtHome());
      game.quit();

      // The chunk was already known from the other computer, so only the time is this one's.
      assertEquals(List.of("chunk_time"), types(body(server.requests().get(2))));

      // The same page again, as after a crash before the cursor was saved.
      SyncFile.save(folder.resolve("journal"), SyncState.start(scope(game)));
      final var nextGame = new Game(server, LINKED, true);
      nextGame.store.open(world());
      nextGame.waitForSync();

      assertEquals(65, nextGame.secondsAtHome());
      nextGame.quit();
    }
  }

  @Test
  void aCopiedSaveSendsTheLinesItInheritedFromAnotherComputer() throws Exception {
    final WorldToOpen original = save("original");
    try (var server = new RecordingServer(page("c.1", OTHER_DEVICE, death()), NOTHING_NEW)) {
      final var game = new Game(server, LINKED, true);
      game.store.open(original);
      game.waitForSync();
      game.quit();
    }
    final WorldToOpen copy = save("copy");
    Files.createDirectories(copy.journalFolder());
    Files.copy(
        folder.resolve("original").resolve(WorldIds.WORLD_FILE),
        folder.resolve("copy").resolve(WorldIds.WORLD_FILE));
    Files.copy(
        original.journalFolder().resolve(JournalStore.EVENTS_FILE),
        copy.journalFolder().resolve(JournalStore.EVENTS_FILE));

    try (var server = new RecordingServer(UNKNOWN_WORLD, confirmed(1))) {
      final var game = new Game(server, LINKED, true);
      game.store.open(copy);
      game.waitForSync();
      game.quit();

      final JsonObject body = body(server.requests().getLast());
      assertEquals(List.of("death"), types(body));
      assertFalse(body.getAsJsonArray("events").get(0).getAsJsonObject().has("device_id"));
    }
  }

  @Test
  void aCopiedGameFolderDoesNotSendTheLinesItInheritedAgain() throws Exception {
    visit(LINKED, true, List.of(death()), UNKNOWN_WORLD, confirmed(1));
    // As in a copied game folder, whose journals name the original's id.
    Files.delete(folder.resolve(WorldIds.COMPUTER_FILE));

    final List<String> requests =
        visit(LINKED, true, List.of(new TrailPoint(TIME, HOME)), UNKNOWN_WORLD, confirmed(1));

    assertEquals(List.of("trail"), types(body(requests.getLast())));
  }

  @Test
  void theEnderChestIsSentWithNothingButTheSentFieldsOfItsItems() throws Exception {
    final List<String> requests =
        visit(LINKED, true, List.of(LATEST_CHEST), UNKNOWN_WORLD, confirmed(1));

    assertEquals(
        "[{\"schema_version\":6,\"data_version\":1,\"type\":\"ender_chest_seen\","
            + "\"time\":\"2026-12-13T10:15:30Z\",\"items\":[{\"id\":\"minecraft:diamond_sword\","
            + "\"count\":1,\"enchantments\":[{\"id\":\"minecraft:sharpness\",\"level\":5}]}]}]",
        body(requests.getLast()).get("events").toString());
    assertTrue(logLines().getLast().contains("Steve Smith"), logLines().getLast());
  }

  @Test
  void aWorldBackedUpOn020SendsItsLatestEnderChestOnce() throws Exception {
    writeLogOf020(OLDER_CHEST, death(), LATEST_CHEST, new TrailPoint(TIME, HOME));
    saveProgress(new SyncProgress(2, 2, logBytes()));

    final List<String> requests = visit(LINKED, true, List.of(), NOTHING_NEW, confirmed(3));
    final List<String> later = visit(LINKED, true, List.of(), NOTHING_NEW, confirmed(4));

    assertOnlyLatestChest(2, requests);
    assertEquals(1, later.size(), later.toString());
  }

  @Test
  void aSendFrom020ThatWasNeverAnsweredIsCountedWithoutItsEnderChests() throws Exception {
    writeLogOf020(OLDER_CHEST, death(), LATEST_CHEST, new TrailPoint(TIME, HOME));
    saveProgress(new SyncProgress(0, 2, 0));

    final List<String> requests =
        visit(
            LINKED,
            true,
            List.of(),
            NOTHING_NEW,
            "409 Conflict\n{\"error\":\"out-of-order\",\"confirmed_event\":2}",
            confirmed(3));

    assertOnlyLatestChest(2, requests);
  }

  @Test
  void aWorldBackedUpOn020ThatStartsOverSendsOnlyItsLatestEnderChest() throws Exception {
    final var trail = new TrailPoint(TIME, HOME);
    writeLogOf020(OLDER_CHEST, death(), LATEST_CHEST, trail);

    final List<String> requests =
        visit(
            LINKED,
            true,
            List.of(),
            page("c.1", thisDevice(), death(), trail),
            NOTHING_NEW,
            confirmed(3));

    assertOnlyLatestChest(2, requests);
  }

  @Test
  void aWorldFrom020DeletedOnTheSiteAndSyncedAgainSendsItsLatestEnderChest() throws Exception {
    writeLogOf020(OLDER_CHEST, death(), LATEST_CHEST, new TrailPoint(TIME, HOME));
    saveProgress(new SyncProgress(2, 2, logBytes()));

    try (var server = new RecordingServer(UNKNOWN_WORLD, UNKNOWN_WORLD, confirmed(3))) {
      final var game = new Game(server, LINKED, true);
      game.store.open(world());
      game.waitForSync();
      assertEquals(SyncStatus.DELETED, game.sync.status());

      game.sync.resumeWorld(LINK.token());
      game.waitForSync();
      game.quit();

      final JsonObject body = body(server.requests().getLast());
      assertEquals(0, body.get("from_event").getAsInt());
      assertEquals(List.of("death", "trail", "ender_chest_seen"), types(body));
    }
  }

  @Test
  void anEnderChestTheSiteHoldsIsCountedWhenTheSyncStartsOver() throws Exception {
    visit(LINKED, true, List.of(LATEST_CHEST, death()), UNKNOWN_WORLD, confirmed(2));
    Files.delete(folder.resolve("journal").resolve(SyncFile.NAME));

    final List<String> requests =
        visit(
            LINKED,
            true,
            List.of(new TrailPoint(TIME, HOME)),
            page(
                "c.1",
                thisDevice(),
                EnderChestContents.received(TIME, List.of(SENT_SWORD)),
                death()),
            NOTHING_NEW,
            confirmed(3));

    assertEquals(2, body(requests.getLast()).get("from_event").getAsInt());
    assertEquals(List.of("trail"), types(body(requests.getLast())));
    assertEquals(1, logLines().stream().filter(line -> line.contains("ender_chest_seen")).count());
  }

  @Test
  void theNewestEnderChestOfTwoComputersIsKeptAndNeverSentBack() throws Exception {
    final var older = EnderChestContents.received(TIME.minusSeconds(60), List.of());
    final var newer = EnderChestContents.received(TIME.plusSeconds(60), List.of(SENT_SWORD));
    visit(LINKED, true, List.of(LATEST_CHEST), UNKNOWN_WORLD, confirmed(1));

    try (var server = new RecordingServer(page("c.1", OTHER_DEVICE, older), NOTHING_NEW)) {
      assertEquals(Optional.of(LATEST_CHEST), enderChestAfterVisit(server));
    }
    try (var server =
        new RecordingServer(page("c.2", OTHER_DEVICE, newer), NOTHING_NEW, NOTHING_NEW)) {
      assertEquals(Optional.of(newer), enderChestAfterVisit(server));
      assertEquals(Optional.of(newer), enderChestAfterVisit(server));
      assertTrue(
          server.requests().stream().allMatch(request -> request.startsWith("GET ")),
          server.requests().toString());
    }
  }

  @Test
  void aMemoryLineOfATypeThatIsNotSyncedIsRefused() throws Exception {
    final String container =
        "200 OK\n{\"cursor\":\"c.1\",\"events\":[{\"schema_version\":6,\"data_version\":1,"
            + "\"device_id\":\"desktop-1\",\"type\":\"container_seen\","
            + "\"time\":\"2026-12-13T10:15:30Z\",\"items\":[]}]}";

    final List<String> requests = visit(LINKED, true, List.of(), container);

    assertEquals(1, requests.size());
  }

  // The last request is the only one that sends lines the site takes.
  private static void assertOnlyLatestChest(int fromEvent, List<String> requests) {
    final JsonObject body = body(requests.getLast());
    assertEquals(fromEvent, body.get("from_event").getAsInt());
    assertEquals(List.of("ender_chest_seen"), types(body));
    final JsonObject line = body.getAsJsonArray("events").get(0).getAsJsonObject();
    assertEquals(LATEST_CHEST.time().toString(), line.get("time").getAsString());
  }

  // A log as 0.2.0 left it, whose ender chest lines hold only the game's items.
  private void writeLogOf020(JournalEvent... events) throws IOException {
    final var record =
        new WorldRecord(
            TIME,
            thisDevice(),
            new WorldInfo(
                "play.example.com:25566", WorldKind.SERVER, "Example", "26.4.1", Optional.empty()));
    final List<String> lines = new ArrayList<>();
    lines.add(JournalFile.eventLine(record, 1));
    for (JournalEvent event : events) {
      final JsonObject line =
          JsonParser.parseString(JournalFile.eventLine(event, 1)).getAsJsonObject();
      line.remove("sent_items");
      lines.add(line.toString());
    }
    Files.createDirectories(folder.resolve("journal"));
    // Files.write would end the lines as Windows does.
    Files.writeString(
        folder.resolve("journal").resolve(JournalStore.EVENTS_FILE),
        String.join("\n", lines) + "\n");
  }

  private long logBytes() throws IOException {
    return Files.size(folder.resolve("journal").resolve(JournalStore.EVENTS_FILE));
  }

  private void saveProgress(SyncProgress progress) {
    final SyncScope scope = SyncScope.of(LINK.token(), "play.example.com:25566", thisDevice());
    SyncFile.save(
        folder.resolve("journal"), SyncState.start(scope).withProgress(progress).withCursor("c.0"));
  }

  private Optional<EnderChestContents> enderChestAfterVisit(RecordingServer server)
      throws Exception {
    final var game = new Game(server, LINKED, true);
    game.store.open(world());
    game.waitForSync();
    final Optional<EnderChestContents> enderChest = game.store.enderChest().get();
    game.quit();
    return enderChest;
  }

  private Optional<Path> syncedWorld(String... answers) throws Exception {
    try (var server = new RecordingServer(answers)) {
      final var game = new Game(server, LINKED, true);
      game.store.open(world());
      game.waitForSync();
      final Optional<Path> synced = game.sync.syncedWorld();
      game.quit();
      return synced;
    }
  }

  private static SyncScope scope(Game game) throws Exception {
    final var deviceId = new CompletableFuture<String>();
    game.worldIds.deviceId().ifPresent(deviceId::complete);
    return SyncScope.of(LINK.token(), "play.example.com:25566", deviceId.get());
  }

  // The requests one visit made.
  private List<String> visit(
      Optional<Credentials> credentials,
      boolean isHistoryOn,
      List<JournalEvent> events,
      String... answers)
      throws Exception {
    try (var server = new RecordingServer(answers)) {
      final var game = new Game(server, credentials, isHistoryOn);
      game.store.open(world());
      game.waitForSync();
      events.forEach(game.store::record);
      game.quit();
      return server.requests();
    }
  }

  private WorldToOpen save(String name) {
    final Path save = folder.resolve(name);
    return new WorldToOpen(
        save.resolve("mcbi").resolve("journal"), new WorldSource.Save(save, 1), name, "26.4.1");
  }

  private String thisDevice() {
    return new WorldIds(folder).deviceId().orElseThrow();
  }

  private List<String> logLines() throws IOException {
    return Files.readAllLines(folder.resolve("journal").resolve(JournalStore.EVENTS_FILE));
  }

  private WorldToOpen world() {
    return history("journal", HistoryNumber.FIRST);
  }

  private WorldToOpen history(String folderName, int number) {
    return new WorldToOpen(
        folder.resolve(folderName),
        new WorldSource.Server("play.example.com:25566", number),
        "Example",
        "26.4.1");
  }

  private static Death death() {
    return new Death(TIME, HOME, Optional.empty(), Optional.empty());
  }

  private static String confirmed(int count) {
    return "200 OK\n{\"confirmed_event\":" + count + "}";
  }

  private static String page(String cursor, String deviceId, JournalEvent... events) {
    final var lines = new JsonArray();
    for (JournalEvent event : events) {
      final JsonObject line =
          JsonParser.parseString(JournalFile.mergedLine(new DeviceEvent(deviceId, event), 1))
              .getAsJsonObject();
      // Only in the log.
      line.remove("complete");
      lines.add(line);
    }
    final var body = new JsonObject();
    body.add("events", lines);
    body.addProperty("cursor", cursor);
    return "200 OK\n" + body;
  }

  private static JsonObject body(String request) {
    return JsonParser.parseString(request.substring(request.indexOf("\r\n\r\n")).strip())
        .getAsJsonObject();
  }

  private static List<String> types(JsonObject body) {
    final List<String> types = new ArrayList<>();
    for (JsonElement event : body.getAsJsonArray("events")) {
      types.add(event.getAsJsonObject().get("type").getAsString());
    }
    return types;
  }

  // One run of the game, wired as McbiClient wires it.
  private final class Game {
    private final WorldIds worldIds = new WorldIds(folder);
    private final JournalStore store = new JournalStore(new SameItemVersions(), worldIds);
    private final AccountState account;
    private final ConfigState config;
    private final WorldSync sync;

    private Game(RecordingServer server, Optional<Credentials> credentials, boolean isHistoryOn)
        throws IOException {
      account =
          new AccountState(
              Optional.of(AccountFile.path(folder, "device-1")),
              new SavedAccount(Optional.empty(), credentials));
      config =
          new ConfigState(
              folder.resolve(ConfigFile.NAME), Config.DEFAULT.withWorldHistoryOn(isHistoryOn));
      sync =
          new WorldSync(
              store,
              new SyncClient(
                  server.site(), new TokenHeaders(() -> Optional.of("device-1")), token -> {}));
      sync.register();
      new WorldHistory(account, config).register(sync::allow);
    }

    // Until the work the journal and sync threads were handed so far is done.
    private void waitForSync() throws Exception {
      store.ask(() -> true).get();
      final var isDone = new CompletableFuture<Boolean>();
      sync.run(() -> isDone.complete(true));
      isDone.get();
    }

    private int secondsAtHome() throws Exception {
      final var seconds = new CompletableFuture<Integer>();
      store.read(
          open -> seconds.complete(open.journal().chunkSeconds().getFirst().seconds()),
          closed -> seconds.complete(-1));
      return seconds.get();
    }

    private void quit() {
      store.close();
      sync.shutdown();
      store.shutdown();
    }
  }

  private static final class SameItemVersions implements ItemVersions {
    @Override
    public int current() {
      return 1;
    }

    @Override
    public JsonObject upgrade(JsonObject item, int dataVersion) {
      return item;
    }
  }
}
