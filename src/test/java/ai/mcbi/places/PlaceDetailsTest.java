package ai.mcbi.places;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import ai.mcbi.account.AccountClient;
import ai.mcbi.answers.FavoritePlace;
import ai.mcbi.answers.FavoritePlaces;
import ai.mcbi.journal.BlockBox;
import ai.mcbi.journal.ChunkLoaded;
import ai.mcbi.journal.ChunkPosition;
import ai.mcbi.journal.ChunkSeconds;
import ai.mcbi.journal.ChunkTime;
import ai.mcbi.journal.ContainerContents;
import ai.mcbi.journal.ContainerFilled;
import ai.mcbi.journal.ContainerPlaced;
import ai.mcbi.journal.Journal;
import ai.mcbi.journal.Place;
import ai.mcbi.journal.StoredItem;
import ai.mcbi.journal.StructureSighting;
import ai.mcbi.journal.WorldInfo;
import ai.mcbi.journal.WorldKind;
import ai.mcbi.journal.WorldRecord;
import ai.mcbi.net.RecordingServer;
import ai.mcbi.net.TokenHeaders;
import ai.mcbi.share.ItemCount;
import ai.mcbi.structures.StructureNames;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PlaceDetailsTest {
  private static final StructureNames NAMES = StructureNames.load();
  private static final String OVERWORLD = "minecraft:overworld";
  private static final String BASE_DIMENSION = "minecraft:steves_world";
  private static final DimensionTypes TYPES = new DimensionTypes(BASE_DIMENSION, OVERWORLD);
  private static final String NETHER = "minecraft:the_nether";
  private static final Instant TIME = Instant.parse("2026-12-13T10:15:30Z");

  // The base is chunks 500 and 501 at z 500; its positions hold digits found nowhere else.
  private static final int BASE_CHUNK = 500;
  private static final int BASE_BLOCK = BASE_CHUNK * 16;

  @Test
  void theRequestCountsContainersAndItemsAndHoldsNoPositionOrDimensionId() throws IOException {
    final Journal journal = sampleJournal();
    final List<PlaceDetails> details =
        favorites(journal).stream()
            .map(place ->
                PlaceDetails.describe(
                    place, TYPES.typeOf(place.dimension()).orElseThrow(), journal, NAMES))
            .toList();

    try (var server = new RecordingServer("503 Unavailable\n{\"error\": \"unavailable\"}")) {
      assertEquals(
          new PlaceNamesAnswer.Failed(),
          new AccountClient(server.site(), new TokenHeaders(() -> Optional.of("device-1")))
              .namePlaces("token-1", details));

      final String request = server.requests().getFirst();
      final String body = request.substring(request.indexOf("\r\n\r\n") + 4);
      assertEquals(
          "{\"places\":[{\"dimension\":\"minecraft:overworld\",\"seconds\":5400,"
              + "\"containers\":{\"minecraft:chest\":2,\"minecraft:furnace\":1},"
              + "\"items\":[{\"id\":\"minecraft:cobblestone\",\"count\":129},"
              + "{\"id\":\"minecraft:coal\",\"count\":1},"
              + "{\"id\":\"minecraft:iron_sword\",\"count\":1}],"
              + "\"biomes\":[\"minecraft:forest\",\"minecraft:plains\"],"
              + "\"structures\":[\"village\"]},"
              + "{\"dimension\":\"minecraft:the_nether\",\"seconds\":700,"
              + "\"containers\":{},\"items\":[],\"biomes\":[],\"structures\":[]}]}",
          body);
      assertEquals(
          "POST /api/mod/places/names HTTP/1.1\r\n"
              + ("Content-Length: " + body.length() + "\r\n")
              + "Host: 127.0.0.1:PORT\r\n"
              + "Authorization: Bearer token-1\r\n"
              + "Content-Type: application/json\r\n"
              + "MCBI-Device-Id: device-1\r\n"
              + "User-Agent: test-agent\r\n\r\n"
              + body,
          request);
      assertFalse(request.contains("steves_world"), request);
      assertFalse(body.contains("80"), body);
      assertFalse(body.contains("50"), body);
    }
  }

  @Test
  void onlyTheTwentyMostCommonItemsAreSent() {
    final var journal = new Journal();
    journal.apply(time(OVERWORLD, 0, 900));
    final List<StoredItem> items = new ArrayList<>();
    for (int i = 10; i < 35; i++) {
      items.add(item("test:item_" + i, i));
    }
    journal.apply(
        new ContainerContents(
            TIME, List.of(new Place(OVERWORLD, 1, 64, 1)), "minecraft:chest", items));

    final List<ItemCount> sent =
        PlaceDetails.describe(favorites(journal).getFirst(), OVERWORLD, journal, NAMES).items();

    assertEquals(20, sent.size());
    assertEquals(new ItemCount("test:item_34", 34), sent.getFirst());
    assertEquals(new ItemCount("test:item_15", 15), sent.getLast());
  }

  @Test
  void onAServerOnlyContainersWithASignThatTheyAreThePlayersAreSent() {
    final var journal = new Journal();
    journal.apply(
        new WorldRecord(
            TIME,
            "computer-1",
            new WorldInfo(
                "play.example.org", WorldKind.SERVER, "Server", "26.4", Optional.empty())));
    journal.apply(time(OVERWORLD, 0, 900));
    final Place placed = new Place(OVERWORLD, 1, 64, 1);
    final Place filled = new Place(OVERWORLD, 3, 64, 1);
    final Place lookedInto = new Place(OVERWORLD, 5, 64, 1);
    journal.apply(new ContainerPlaced(TIME, placed, Optional.empty(), "minecraft:chest"));
    journal.apply(contents("minecraft:chest", placed, item("minecraft:coal", 1)));
    journal.apply(contents("minecraft:barrel", filled, item("minecraft:stone", 2)));
    journal.apply(contents("minecraft:hopper", lookedInto, item("minecraft:diamond", 3)));
    journal.apply(new ContainerFilled(TIME, List.of(filled)));
    journal.apply(
        new ContainerPlaced(
            TIME, new Place(OVERWORLD, 7, 64, 1), Optional.empty(), "minecraft:dropper"));

    final PlaceDetails sent =
        PlaceDetails.describe(favorites(journal).getFirst(), OVERWORLD, journal, NAMES);

    assertEquals(3, favorites(journal).getFirst().containerCount());
    assertEquals(
        Map.of("minecraft:chest", 1, "minecraft:barrel", 1, "minecraft:dropper", 1),
        sent.containers());
    assertEquals(
        List.of(new ItemCount("minecraft:stone", 2), new ItemCount("minecraft:coal", 1)),
        sent.items());
  }

  private static ContainerContents contents(String blockId, Place place, StoredItem item) {
    return new ContainerContents(TIME, List.of(place), blockId, List.of(item));
  }

  private static Journal sampleJournal() {
    final var journal = new Journal();
    journal.apply(time(BASE_DIMENSION, BASE_CHUNK, 4800));
    journal.apply(time(BASE_DIMENSION, BASE_CHUNK + 1, 600));
    journal.apply(time(NETHER, BASE_CHUNK, 700));
    journal.apply(chunk(BASE_CHUNK, "minecraft:plains"));
    journal.apply(chunk(BASE_CHUNK + 1, "minecraft:forest", "minecraft:plains"));
    journal.apply(chunk(BASE_CHUNK + 2, "minecraft:desert"));
    journal.apply(
        container(
            "minecraft:chest",
            0,
            item("minecraft:cobblestone", 64),
            item("minecraft:cobblestone", 64),
            new StoredItem(
                "{\"id\":\"minecraft:iron_sword\",\"count\":1,\"components\":"
                    + "{\"minecraft:custom_name\":\"Steve's\"}}")));
    journal.apply(container("minecraft:chest", 16, item("minecraft:cobblestone", 1)));
    journal.apply(container("minecraft:furnace", 5, new StoredItem("{\"id\":\"minecraft:coal\"}")));
    journal.apply(container("minecraft:barrel", 32, item("minecraft:diamond", 64)));
    journal.apply(structure("minecraft:village_plains", BASE_BLOCK + 31, BASE_BLOCK + 60));
    journal.apply(structure("minecraft:mineshaft", BASE_BLOCK + 32, BASE_BLOCK + 60));
    journal.apply(structure("othermod:tower", BASE_BLOCK, BASE_BLOCK + 10));
    return journal;
  }

  private static List<FavoritePlace> favorites(Journal journal) {
    return FavoritePlaces.findFavorites(journal.chunkSeconds(), journal.playersContainers());
  }

  // At the base, or at chunk 0 when x is 0.
  private static ChunkTime time(String dimension, int x, int seconds) {
    final int z = x == 0 ? 0 : BASE_CHUNK;
    return new ChunkTime(
        TIME, List.of(new ChunkSeconds(new ChunkPosition(dimension, x, z), seconds)));
  }

  private static ChunkLoaded chunk(int x, String... biomes) {
    return new ChunkLoaded(TIME, BASE_DIMENSION, x, BASE_CHUNK, List.of(biomes));
  }

  // offset is how many blocks east of the base's corner the container stands.
  private static ContainerContents container(String block, int offset, StoredItem... items) {
    return new ContainerContents(
        TIME,
        List.of(new Place(BASE_DIMENSION, BASE_BLOCK + offset, 64, BASE_BLOCK)),
        block,
        Arrays.asList(items));
  }

  private static StoredItem item(String id, int count) {
    return new StoredItem("{\"id\":\"" + id + "\",\"count\":" + count + "}");
  }

  private static StructureSighting structure(String id, int minX, int maxX) {
    return new StructureSighting(
        TIME,
        id,
        BASE_DIMENSION,
        minX >> 4,
        BASE_CHUNK,
        new BlockBox(minX, 60, BASE_BLOCK, maxX, 80, BASE_BLOCK + 10),
        Optional.empty());
  }
}
