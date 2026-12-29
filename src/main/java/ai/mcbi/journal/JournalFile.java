package ai.mcbi.journal;

import ai.mcbi.IdFormat;
import ai.mcbi.Mcbi;
import ai.mcbi.places.PlaceName;
import ai.mcbi.structures.EndCityShips;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

// Lines of events.jsonl and the state.json file, described in docs/journal-format.md; change both
// together.
public final class JournalFile {
  public static final int SCHEMA_VERSION = 6;
  // No released mod wrote version 1.
  private static final int OLDEST_SCHEMA_VERSION = 2;
  // A version 2 journal has no chunk_time events and no chunk_seconds.
  private static final int CHUNK_TIME_SCHEMA_VERSION = 3;
  // An End City in a version 2 or 3 journal has no has_ship.
  private static final int SHIP_SCHEMA_VERSION = 4;
  // A version 4 journal has no structure_located, world, trail or favorite_place events, and no
  // located_structures, world or favorite_places.
  private static final int LOCATED_SCHEMA_VERSION = 5;
  private static final Set<String> ADDED_IN_VERSION_5 =
      Set.of("structure_located", "world", "trail", "favorite_place");
  // A version 5 journal has none of these events, and no villager_trades, placed_containers or
  // filled_containers.
  private static final int SESSION_SCHEMA_VERSION = 6;
  private static final Set<String> ADDED_IN_VERSION_6 =
      Set.of(
          "session_start",
          "session_end",
          "villager_trades",
          "container_placed",
          "container_filled",
          "villager_seen",
          "villager_gone",
          "portal_star");

  static final String CHUNK_LOADED = "chunk_loaded";
  static final String STRUCTURE_SEEN = "structure_seen";
  static final String STRUCTURE_LOCATED = "structure_located";
  static final String DEATH = "death";
  static final String PORTAL_TRIP = "portal_trip";
  static final String PORTAL_STAR = "portal_star";
  private static final String CONTAINER_SEEN = "container_seen";
  private static final String CONTAINER_GONE = "container_gone";
  static final String ENDER_CHEST_SEEN = "ender_chest_seen";
  private static final String CHUNK_TIME = "chunk_time";
  static final String WORLD = "world";
  private static final String TRAIL = "trail";
  private static final String FAVORITE_PLACE = "favorite_place";
  static final String SESSION_START = "session_start";
  static final String SESSION_END = "session_end";
  private static final String VILLAGER_TRADES = "villager_trades";
  private static final String VILLAGER_SEEN = "villager_seen";
  private static final String VILLAGER_GONE = "villager_gone";
  private static final String CONTAINER_PLACED = "container_placed";
  private static final String CONTAINER_FILLED = "container_filled";

  // Not in a state version 0.2.0 writes.
  private static final String VILLAGER_SIGHTINGS = "villager_sightings";
  private static final String PORTAL_STARS = "portal_stars";

  // The items of an ender chest line in the form mcbi.ai is sent.
  private static final String SENT_ITEMS = "sent_items";
  // False on an ender chest line from another computer, whose items are in that form themselves.
  private static final String COMPLETE = "complete";

  // The lines that may leave this computer, once the player lets them. Never a container, whose it
  // is or its items.
  private static final Set<String> SYNCED_TYPES =
      Set.of(
          CHUNK_LOADED,
          STRUCTURE_SEEN,
          STRUCTURE_LOCATED,
          DEATH,
          PORTAL_TRIP,
          PORTAL_STAR,
          CHUNK_TIME,
          TRAIL,
          FAVORITE_PLACE,
          SESSION_START,
          SESSION_END,
          VILLAGER_TRADES,
          VILLAGER_SEEN,
          VILLAGER_GONE,
          ENDER_CHEST_SEEN);

  private JournalFile() {}

  // A line of the log as mcbi.ai is sent it. Empty for a line that is never sent. The sync numbers
  // the lines this returns, so it must never answer differently for a line already in a log.
  public static Optional<JsonObject> syncedLine(JsonObject line) {
    final String type = string(line, "type");
    if (!SYNCED_TYPES.contains(type)) {
      return Optional.empty();
    }
    return ENDER_CHEST_SEEN.equals(type) ? syncedEnderChest(line) : Optional.of(line);
  }

  // Version 0.2.0 wrote ender chest lines without sent_items and never sent them.
  private static Optional<JsonObject> syncedEnderChest(JsonObject line) {
    final JsonObject synced = line.deepCopy();
    if (line.has(COMPLETE)) {
      synced.remove(COMPLETE);
      return Optional.of(synced);
    }
    if (!line.has(SENT_ITEMS)) {
      return Optional.empty();
    }
    synced.add("items", synced.remove(SENT_ITEMS));
    return Optional.of(synced);
  }

  // Reads a line as mcbi.ai sends it. Throws JsonParseException when the line is not of a synced
  // type or not one this version reads.
  public static JournalEvent readSynced(JsonObject line) {
    final int version = integer(line, "schema_version");
    if (version < OLDEST_SCHEMA_VERSION || version > SCHEMA_VERSION) {
      throw new JsonParseException("unknown schema_version " + version);
    }
    if (!SYNCED_TYPES.contains(string(line, "type"))) {
      throw new JsonParseException("a line of a type that is not synced");
    }
    return syncedEvent(line, version);
  }

  // A line another computer recorded.
  public static String mergedLine(DeviceEvent merged, int dataVersion) {
    final JsonObject line = lineObject(merged.event(), dataVersion);
    line.addProperty("device_id", merged.deviceId());
    return line.toString();
  }

  // One line of events.jsonl, without its line break.
  public static String eventLine(JournalEvent event, int dataVersion) {
    return lineObject(event, dataVersion).toString();
  }

  private static JsonObject lineObject(JournalEvent event, int dataVersion) {
    final var line = new JsonObject();
    line.addProperty("schema_version", SCHEMA_VERSION);
    line.addProperty("data_version", dataVersion);
    line.addProperty("type", type(event));
    for (Map.Entry<String, JsonElement> field : body(event).entrySet()) {
      line.add(field.getKey(), field.getValue());
    }
    return line;
  }

  // eventCount is how many lines of events.jsonl the state reflects.
  public static String state(Journal journal, int eventCount, int dataVersion) {
    final var root = new JsonObject();
    root.addProperty("schema_version", SCHEMA_VERSION);
    root.addProperty("data_version", dataVersion);
    root.addProperty("event_count", eventCount);
    root.add("chunks", arrayOf(journal.chunks(), JournalFile::chunk));
    root.add("structures", arrayOf(journal.structures(), JournalFile::structure));
    root.add("located_structures", arrayOf(journal.locatedStructures(), JournalFile::located));
    root.add("deaths", arrayOf(journal.deaths(), JournalFile::death));
    root.add("portal_trips", arrayOf(journal.portalTrips(), JournalFile::portalTrip));
    root.add(PORTAL_STARS, arrayOf(journal.portalStars(), JournalFile::portalStar));
    root.add("containers", arrayOf(journal.containers(), JournalFile::container));
    journal.enderChest().ifPresent(contents -> root.add("ender_chest", enderChest(contents)));
    root.add("chunk_seconds", arrayOf(journal.chunkSeconds(), JournalFile::chunkSeconds));
    root.add("favorite_places", arrayOf(journal.namedPlaces(), JournalFile::namedPlace));
    root.add("villager_trades", arrayOf(journal.villagerTrades(), JournalFile::villagerTrades));
    root.add(
        VILLAGER_SIGHTINGS, arrayOf(journal.villagerSightings(), JournalFile::villagerSighting));
    root.add(
        "placed_containers", arrayOf(journal.placedContainers(), JournalFile::containerPlaced));
    root.add("filled_containers", arrayOf(journal.filledContainers(), JournalFile::place));
    journal.world().ifPresent(world -> root.add("world", world(world)));
    return new GsonBuilder().setPrettyPrinting().create().toJson(root);
  }

  // Starts from state.json when it can be read and applies the events it does not reflect yet, or
  // rebuilds the journal from every event when it cannot.
  public static JournalRead read(
      Optional<String> stateText, List<String> eventLines, ItemVersions items) {
    var start = new JournalRead.Loaded(new Journal(), 0, Set.of());
    if (stateText.isPresent()) {
      switch (readState(stateText.get(), items)) {
        case JournalRead.Loaded loaded -> start = loaded;
        case JournalRead.TooNew tooNew -> {
          return tooNew;
        }
        case JournalRead.Unreadable unreadable ->
            Mcbi.LOGGER.warn(
                "Rebuilding the journal from its events: state.json is invalid: {}",
                unreadable.reason());
      }
    }
    final Journal journal = start.journal();
    final int reflected = Math.min(start.eventCount(), eventLines.size());
    if (journal.enderChest().stream().anyMatch(contents -> contents.sentItems().isEmpty())) {
      applyAgain(journal, eventLines.subList(0, reflected), Set.of(ENDER_CHEST_SEEN), items);
    }
    if (!start.leftOut().isEmpty()) {
      applyAgain(journal, eventLines.subList(0, reflected), start.leftOut(), items);
    }
    for (int i = reflected; i < eventLines.size(); i++) {
      try {
        final JsonObject line = asObject(JsonParser.parseString(eventLines.get(i)), "the line");
        final int version = integer(line, "schema_version");
        if (version > SCHEMA_VERSION) {
          return new JournalRead.TooNew(version);
        }
        if (version < OLDEST_SCHEMA_VERSION) {
          return new JournalRead.Unreadable("unknown schema_version " + version);
        }
        journal.apply(event(line, version, items));
      } catch (JsonParseException exception) {
        return new JournalRead.Unreadable(
            "events.jsonl line " + (i + 1) + ": " + exception.getMessage());
      }
    }
    return new JournalRead.Loaded(journal, start.eventCount(), Set.of());
  }

  // Version 0.2.0 leaves sent_items, complete, the villager sightings and the portal stars out of a
  // state it writes,
  // and the lines the state reflects still have them. The journal opens without a line that cannot
  // be read here.
  private static void applyAgain(
      Journal journal, List<String> reflectedLines, Set<String> types, ItemVersions items) {
    for (String text : reflectedLines) {
      try {
        final JsonObject line = asObject(JsonParser.parseString(text), "the line");
        if (types.contains(string(line, "type"))) {
          journal.apply(event(line, integer(line, "schema_version"), items));
        }
      } catch (JsonParseException exception) {
        Mcbi.LOGGER.warn(
            "Skipping a line of events.jsonl that cannot be read: {}", exception.getMessage());
      }
    }
  }

  private static String type(JournalEvent event) {
    return switch (event) {
      case ChunkLoaded chunk -> CHUNK_LOADED;
      case StructureSighting sighting -> STRUCTURE_SEEN;
      case LocatedStructure located -> STRUCTURE_LOCATED;
      case Death death -> DEATH;
      case PortalTrip trip -> PORTAL_TRIP;
      case PortalStar star -> PORTAL_STAR;
      case ContainerContents contents -> CONTAINER_SEEN;
      case ContainerGone gone -> CONTAINER_GONE;
      case EnderChestContents contents -> ENDER_CHEST_SEEN;
      case ChunkTime time -> CHUNK_TIME;
      case WorldRecord world -> WORLD;
      case TrailPoint point -> TRAIL;
      case NamedPlace place -> FAVORITE_PLACE;
      case SessionStart start -> SESSION_START;
      case SessionEnd end -> SESSION_END;
      case VillagerTrades trades -> VILLAGER_TRADES;
      case VillagerSeen seen -> VILLAGER_SEEN;
      case VillagerGone gone -> VILLAGER_GONE;
      case ContainerPlaced placed -> CONTAINER_PLACED;
      case ContainerFilled filled -> CONTAINER_FILLED;
    };
  }

  private static JsonObject body(JournalEvent event) {
    return switch (event) {
      case ChunkLoaded chunk -> chunk(chunk);
      case StructureSighting sighting -> structure(sighting);
      case LocatedStructure located -> located(located);
      case Death death -> death(death);
      case PortalTrip trip -> portalTrip(trip);
      case PortalStar star -> portalStar(star);
      case ContainerContents contents -> container(contents);
      case ContainerGone gone -> containerGone(gone);
      case EnderChestContents contents -> enderChest(contents);
      case ChunkTime time -> chunkTime(time);
      case WorldRecord world -> world(world);
      case TrailPoint point -> trailPoint(point);
      case NamedPlace place -> namedPlace(place);
      case SessionStart start -> timed(start);
      case SessionEnd end -> sessionEnd(end);
      case VillagerTrades trades -> villagerTrades(trades);
      case VillagerSighting sighting -> villagerSighting(sighting);
      case ContainerPlaced placed -> containerPlaced(placed);
      case ContainerFilled filled -> containerFilled(filled);
    };
  }

  private static JournalEvent event(JsonObject line, int schemaVersion, ItemVersions items) {
    final int dataVersion = integer(line, "data_version");
    final String type = string(line, "type");
    if (CHUNK_TIME.equals(type) && schemaVersion < CHUNK_TIME_SCHEMA_VERSION) {
      throw new JsonParseException(CHUNK_TIME + " in a schema_version " + schemaVersion + " line");
    }
    final boolean isTooEarly =
        (ADDED_IN_VERSION_5.contains(type) && schemaVersion < LOCATED_SCHEMA_VERSION)
            || (ADDED_IN_VERSION_6.contains(type) && schemaVersion < SESSION_SCHEMA_VERSION);
    if (isTooEarly) {
      throw new JsonParseException(type + " in a schema_version " + schemaVersion + " line");
    }
    return switch (type) {
      case CONTAINER_SEEN -> readContainer(line, dataVersion, items);
      case CONTAINER_GONE -> readContainerGone(line);
      case ENDER_CHEST_SEEN -> readEnderChest(line, dataVersion, items);
      case CONTAINER_PLACED -> readContainerPlaced(line);
      case CONTAINER_FILLED -> new ContainerFilled(instant(line, "time"), readPlaces(line));
      case WORLD -> readWorld(line);
      default -> syncedEvent(line, schemaVersion);
    };
  }

  private static JournalEvent syncedEvent(JsonObject line, int schemaVersion) {
    final String type = string(line, "type");
    return switch (type) {
      case CHUNK_LOADED -> readChunk(line);
      case STRUCTURE_SEEN -> readStructure(line, schemaVersion);
      case STRUCTURE_LOCATED -> readLocated(line);
      case DEATH -> readDeath(line);
      case PORTAL_TRIP -> readPortalTrip(line);
      case PORTAL_STAR -> readPortalStar(line);
      case CHUNK_TIME -> readChunkTime(line);
      case TRAIL -> new TrailPoint(instant(line, "time"), readPlace(object(line, "place")));
      case FAVORITE_PLACE -> readNamedPlace(line);
      case SESSION_START -> new SessionStart(instant(line, "time"));
      case SESSION_END -> new SessionEnd(instant(line, "time"), countField(line, "paused_seconds"));
      case VILLAGER_TRADES -> readVillagerTrades(line);
      case VILLAGER_SEEN -> readVillagerSeen(line);
      case VILLAGER_GONE -> readVillagerGone(line);
      case ENDER_CHEST_SEEN -> readReceivedEnderChest(line);
      default -> throw new JsonParseException("unknown event type " + type);
    };
  }

  private static JournalRead readState(String text, ItemVersions items) {
    try {
      final JsonObject root = asObject(JsonParser.parseString(text), "the file");
      final int version = integer(root, "schema_version");
      if (version > SCHEMA_VERSION) {
        return new JournalRead.TooNew(version);
      }
      if (version < OLDEST_SCHEMA_VERSION) {
        return new JournalRead.Unreadable("unknown schema_version " + version);
      }
      final int dataVersion = integer(root, "data_version");
      final var journal = new Journal();
      list(root, "chunks", JournalFile::readChunk).forEach(journal::apply);
      list(root, "structures", object -> readStructure(object, version)).forEach(journal::apply);
      if (version >= LOCATED_SCHEMA_VERSION) {
        list(root, "located_structures", JournalFile::readLocated).forEach(journal::apply);
      }
      list(root, "deaths", JournalFile::readDeath).forEach(journal::apply);
      list(root, "portal_trips", JournalFile::readPortalTrip).forEach(journal::apply);
      // Before the containers, since placing one ends the record of what stood there.
      if (version >= SESSION_SCHEMA_VERSION) {
        list(root, "placed_containers", JournalFile::readContainerPlaced).forEach(journal::apply);
      }
      list(root, "containers", object -> readContainer(object, dataVersion, items))
          .forEach(journal::apply);
      if (root.has("ender_chest")) {
        journal.apply(readEnderChest(object(root, "ender_chest"), dataVersion, items));
      }
      if (version >= CHUNK_TIME_SCHEMA_VERSION) {
        journal.addSeconds(list(root, "chunk_seconds", JournalFile::readChunkSeconds));
      }
      if (root.has("favorite_places")) {
        list(root, "favorite_places", JournalFile::readNamedPlace).forEach(journal::apply);
      }
      if (version >= SESSION_SCHEMA_VERSION) {
        list(root, "villager_trades", JournalFile::readVillagerTrades).forEach(journal::apply);
        if (root.has(VILLAGER_SIGHTINGS)) {
          list(root, VILLAGER_SIGHTINGS, JournalFile::readVillagerSighting).forEach(journal::apply);
        }
        list(root, "filled_containers", JournalFile::readPlace)
            .forEach(place -> journal.apply(new ContainerFilled(Instant.EPOCH, List.of(place))));
      }
      if (root.has("world")) {
        journal.apply(readWorld(object(root, "world")));
      }
      if (root.has(PORTAL_STARS)) {
        list(root, PORTAL_STARS, JournalFile::readPortalStar).forEach(journal::apply);
      }
      return new JournalRead.Loaded(journal, integer(root, "event_count"), leftOut(root));
    } catch (JsonParseException exception) {
      return new JournalRead.Unreadable(exception.getMessage());
    }
  }

  private static Set<String> leftOut(JsonObject state) {
    final Set<String> types = new HashSet<>();
    if (!state.has(VILLAGER_SIGHTINGS)) {
      types.addAll(Set.of(VILLAGER_SEEN, VILLAGER_GONE));
    }
    if (!state.has(PORTAL_STARS)) {
      types.add(PORTAL_STAR);
    }
    return types;
  }

  private static <T> JsonArray arrayOf(List<T> values, Function<T, JsonObject> writer) {
    final var array = new JsonArray();
    for (T value : values) {
      array.add(writer.apply(value));
    }
    return array;
  }

  private static JsonObject chunk(ChunkLoaded chunk) {
    final var object = timed(chunk);
    object.addProperty("dimension", chunk.dimension());
    object.addProperty("x", chunk.x());
    object.addProperty("z", chunk.z());
    final var biomes = new JsonArray();
    chunk.biomes().forEach(biomes::add);
    object.add("biomes", biomes);
    return object;
  }

  private static JsonObject structure(StructureSighting sighting) {
    final var startChunk = new JsonObject();
    startChunk.addProperty("x", sighting.startChunkX());
    startChunk.addProperty("z", sighting.startChunkZ());
    final var object = timed(sighting);
    object.addProperty("id", sighting.id());
    object.addProperty("dimension", sighting.dimension());
    object.add("start_chunk", startChunk);
    object.add("box", box(sighting.box()));
    sighting.hasShip().ifPresent(hasShip -> object.addProperty("has_ship", hasShip));
    return object;
  }

  private static JsonObject box(BlockBox box) {
    final var object = new JsonObject();
    object.addProperty("min_x", box.minX());
    object.addProperty("min_y", box.minY());
    object.addProperty("min_z", box.minZ());
    object.addProperty("max_x", box.maxX());
    object.addProperty("max_y", box.maxY());
    object.addProperty("max_z", box.maxZ());
    return object;
  }

  private static JsonObject located(LocatedStructure located) {
    final var object = timed(located);
    object.addProperty("id", located.id());
    object.addProperty("dimension", located.dimension());
    object.addProperty("x", located.x());
    object.addProperty("z", located.z());
    object.addProperty("source", located.source().journalName());
    return object;
  }

  private static JsonObject death(Death death) {
    final var object = timed(death);
    object.add("place", place(death.place()));
    death.cause().ifPresent(cause -> object.addProperty("cause", cause));
    death.killer().ifPresent(killer -> object.addProperty("killer", killer));
    return object;
  }

  private static JsonObject portalTrip(PortalTrip trip) {
    final var object = timed(trip);
    object.add("from", place(trip.from()));
    object.add("to", place(trip.to()));
    return object;
  }

  private static JsonObject portalStar(PortalStar star) {
    final JsonObject object = timed(star);
    object.add("place", place(star.place()));
    object.addProperty("starred", star.isStarred());
    return object;
  }

  private static JsonObject container(ContainerContents contents) {
    final var object = timed(contents);
    object.add("places", arrayOf(contents.places(), JournalFile::place));
    object.addProperty("block", contents.blockId());
    object.add("items", items(contents.items()));
    return object;
  }

  private static JsonObject containerGone(ContainerGone gone) {
    final var object = timed(gone);
    object.add("places", arrayOf(gone.places(), JournalFile::place));
    return object;
  }

  private static JsonObject enderChest(EnderChestContents contents) {
    final var object = timed(contents);
    final Optional<JsonArray> sentItems =
        contents.sentItems().map(items -> arrayOf(items, SentItem::toJson));
    if (contents.gameItems().isEmpty()) {
      object.add("items", sentItems.orElseThrow());
      object.addProperty(COMPLETE, false);
      return object;
    }
    object.add("items", items(contents.gameItems().get()));
    sentItems.ifPresent(items -> object.add(SENT_ITEMS, items));
    return object;
  }

  private static JsonObject chunkTime(ChunkTime time) {
    final JsonObject object = timed(time);
    object.add("chunk_seconds", arrayOf(time.chunkSeconds(), JournalFile::chunkSeconds));
    return object;
  }

  private static JsonObject chunkSeconds(ChunkSeconds chunk) {
    final JsonObject object = new JsonObject();
    object.addProperty("dimension", chunk.chunk().dimension());
    object.addProperty("x", chunk.chunk().x());
    object.addProperty("z", chunk.chunk().z());
    object.addProperty("seconds", chunk.seconds());
    return object;
  }

  // The seed is text because a JSON number cannot hold every 64-bit seed exactly.
  private static JsonObject world(WorldRecord changed) {
    final WorldInfo world = changed.world();
    final JsonObject object = timed(changed);
    object.addProperty("world_id", world.id());
    object.addProperty("name", world.name());
    object.addProperty("kind", world.kind().journalName());
    object.addProperty("game_version", world.gameVersion());
    world.seed().ifPresent(seed -> object.addProperty("seed", seed.toString()));
    object.addProperty("device_id", changed.deviceId());
    return object;
  }

  private static JsonObject trailPoint(TrailPoint point) {
    final JsonObject object = timed(point);
    object.add("place", place(point.place()));
    return object;
  }

  private static JsonObject namedPlace(NamedPlace place) {
    final JsonObject object = timed(place);
    object.addProperty("dimension", place.chunk().dimension());
    object.addProperty("x", place.chunk().x());
    object.addProperty("z", place.chunk().z());
    place.name().writeTo(object);
    return object;
  }

  private static JsonObject sessionEnd(SessionEnd end) {
    final JsonObject object = timed(end);
    object.addProperty("paused_seconds", end.pausedSeconds());
    return object;
  }

  private static JsonObject villagerTrades(VillagerTrades trades) {
    final JsonObject object = timed(trades);
    object.addProperty("villager_id", trades.villagerId());
    object.addProperty("profession", trades.profession());
    object.addProperty("level", trades.level());
    object.add("place", place(trades.place()));
    object.add("offers", arrayOf(trades.offers(), JournalFile::tradeOffer));
    return object;
  }

  // In the state, a villager that is gone is the one without a place.
  private static JsonObject villagerSighting(VillagerSighting sighting) {
    final JsonObject object = timed(sighting);
    object.addProperty("villager_id", sighting.villagerId());
    if (sighting instanceof VillagerSeen seen) {
      object.add("place", place(seen.place()));
    }
    return object;
  }

  private static JsonObject tradeOffer(TradeOffer offer) {
    final JsonObject object = new JsonObject();
    object.add("costs", arrayOf(offer.costs(), JournalFile::tradeItem));
    object.add("gives", tradeItem(offer.gives()));
    object.add("enchantments", arrayOf(offer.enchantments(), TradeEnchantment::toJson));
    object.addProperty("uses", offer.uses());
    object.addProperty("max_uses", offer.maxUses());
    object.addProperty("sold_out", offer.isSoldOut());
    return object;
  }

  private static JsonObject tradeItem(TradeItem item) {
    final JsonObject object = new JsonObject();
    object.addProperty("id", item.id());
    object.addProperty("count", item.count());
    return object;
  }

  private static JsonObject containerPlaced(ContainerPlaced placed) {
    final JsonObject object = timed(placed);
    object.add("place", place(placed.place()));
    placed.otherHalf().ifPresent(half -> object.add("other_half", place(half)));
    object.addProperty("block", placed.blockId());
    return object;
  }

  private static JsonObject containerFilled(ContainerFilled filled) {
    final JsonObject object = timed(filled);
    object.add("places", arrayOf(filled.places(), JournalFile::place));
    return object;
  }

  private static JsonObject timed(JournalEvent event) {
    final var object = new JsonObject();
    object.addProperty("time", event.time().toString());
    return object;
  }

  private static JsonObject place(Place place) {
    final var object = new JsonObject();
    object.addProperty("dimension", place.dimension());
    object.addProperty("x", place.x());
    object.addProperty("y", place.y());
    object.addProperty("z", place.z());
    return object;
  }

  private static JsonArray items(List<StoredItem> items) {
    final var array = new JsonArray();
    for (StoredItem item : items) {
      array.add(JsonParser.parseString(item.json()));
    }
    return array;
  }

  private static ChunkLoaded readChunk(JsonObject object) {
    final List<String> biomes = new ArrayList<>();
    for (JsonElement biome : array(object, "biomes")) {
      biomes.add(asString(biome, "biomes"));
    }
    return new ChunkLoaded(
        instant(object, "time"),
        string(object, "dimension"),
        integer(object, "x"),
        integer(object, "z"),
        biomes);
  }

  private static StructureSighting readStructure(JsonObject object, int schemaVersion) {
    final JsonObject startChunk = object(object, "start_chunk");
    final String id = string(object, "id");
    final Optional<Boolean> hasShip = optionalBoolean(object, "has_ship");
    if (hasShip.isPresent() && schemaVersion < SHIP_SCHEMA_VERSION) {
      throw new JsonParseException("has_ship in a schema_version " + schemaVersion + " structure");
    }
    if (hasShip.isPresent() && !EndCityShips.END_CITY.equals(id)) {
      throw new JsonParseException("has_ship on " + id);
    }
    return new StructureSighting(
        instant(object, "time"),
        id,
        string(object, "dimension"),
        integer(startChunk, "x"),
        integer(startChunk, "z"),
        readBox(object(object, "box")),
        hasShip);
  }

  private static BlockBox readBox(JsonObject object) {
    return new BlockBox(
        integer(object, "min_x"),
        integer(object, "min_y"),
        integer(object, "min_z"),
        integer(object, "max_x"),
        integer(object, "max_y"),
        integer(object, "max_z"));
  }

  private static LocatedStructure readLocated(JsonObject object) {
    final String source = string(object, "source");
    return new LocatedStructure(
        instant(object, "time"),
        string(object, "id"),
        string(object, "dimension"),
        integer(object, "x"),
        integer(object, "z"),
        LocateSource.fromJournalName(source)
            .orElseThrow(() -> new JsonParseException("unknown source " + source)));
  }

  private static Death readDeath(JsonObject object) {
    return new Death(
        instant(object, "time"),
        readPlace(object(object, "place")),
        optionalString(object, "cause"),
        optionalString(object, "killer"));
  }

  private static PortalTrip readPortalTrip(JsonObject object) {
    return new PortalTrip(
        instant(object, "time"),
        readPlace(object(object, "from")),
        readPlace(object(object, "to")));
  }

  private static PortalStar readPortalStar(JsonObject object) {
    return new PortalStar(
        instant(object, "time"),
        readPlace(object(object, "place")),
        optionalBoolean(object, "starred")
            .orElseThrow(() -> new JsonParseException("starred is missing")));
  }

  private static ContainerContents readContainer(
      JsonObject object, int dataVersion, ItemVersions items) {
    return new ContainerContents(
        instant(object, "time"),
        readPlaces(object),
        string(object, "block"),
        readItems(object, dataVersion, items));
  }

  private static ContainerGone readContainerGone(JsonObject object) {
    return new ContainerGone(instant(object, "time"), readPlaces(object));
  }

  private static EnderChestContents readEnderChest(
      JsonObject object, int dataVersion, ItemVersions items) {
    if (!optionalBoolean(object, COMPLETE).orElse(true)) {
      return readReceivedEnderChest(object);
    }
    return new EnderChestContents(
        instant(object, "time"),
        Optional.of(readItems(object, dataVersion, items)),
        object.has(SENT_ITEMS)
            ? Optional.of(list(object, SENT_ITEMS, JournalFile::readSentItem))
            : Optional.empty());
  }

  private static EnderChestContents readReceivedEnderChest(JsonObject object) {
    return EnderChestContents.received(
        instant(object, "time"), list(object, "items", JournalFile::readSentItem));
  }

  private static SentItem readSentItem(JsonObject object) {
    return readHeldItem(object)
        .withContents(optionalList(object, "contents", JournalFile::readHeldItem));
  }

  // An item in a shulker box or bundle, which has no contents.
  private static SentItem readHeldItem(JsonObject object) {
    return new SentItem(
        string(object, "id"),
        countField(object, "count"),
        optionalList(object, "enchantments", JournalFile::readEnchantment),
        optionalString(object, "potion"),
        List.of());
  }

  private static ChunkTime readChunkTime(JsonObject object) {
    return new ChunkTime(
        instant(object, "time"), list(object, "chunk_seconds", JournalFile::readChunkSeconds));
  }

  private static ChunkSeconds readChunkSeconds(JsonObject object) {
    final int seconds = integer(object, "seconds");
    if (seconds <= 0) {
      throw new JsonParseException("seconds is not positive");
    }
    return new ChunkSeconds(
        new ChunkPosition(string(object, "dimension"), integer(object, "x"), integer(object, "z")),
        seconds);
  }

  private static WorldRecord readWorld(JsonObject object) {
    final String kind = string(object, "kind");
    return new WorldRecord(
        instant(object, "time"),
        string(object, "device_id"),
        new WorldInfo(
            string(object, "world_id"),
            WorldKind.fromJournalName(kind)
                .orElseThrow(() -> new JsonParseException("unknown kind " + kind)),
            string(object, "name"),
            string(object, "game_version"),
            optionalString(object, "seed").map(JournalFile::seed)));
  }

  private static long seed(String text) {
    try {
      return Long.parseLong(text);
    } catch (NumberFormatException exception) {
      throw new JsonParseException("seed is not a whole number");
    }
  }

  private static NamedPlace readNamedPlace(JsonObject object) {
    return new NamedPlace(
        instant(object, "time"),
        new ChunkPosition(string(object, "dimension"), integer(object, "x"), integer(object, "z")),
        PlaceName.read(object)
            .orElseThrow(() -> new JsonParseException("name or kind is not one the mod shows")));
  }

  private static ContainerPlaced readContainerPlaced(JsonObject object) {
    return new ContainerPlaced(
        instant(object, "time"),
        readPlace(object(object, "place")),
        object.has("other_half")
            ? Optional.of(readPlace(object(object, "other_half")))
            : Optional.empty(),
        string(object, "block"));
  }

  private static VillagerTrades readVillagerTrades(JsonObject object) {
    return new VillagerTrades(
        instant(object, "time"),
        villagerId(object),
        string(object, "profession"),
        countField(object, "level"),
        readPlace(object(object, "place")),
        list(object, "offers", JournalFile::readTradeOffer));
  }

  // For the state, where only the place tells the two apart.
  private static VillagerSighting readVillagerSighting(JsonObject object) {
    return object.has("place") ? readVillagerSeen(object) : readVillagerGone(object);
  }

  private static VillagerSeen readVillagerSeen(JsonObject object) {
    return new VillagerSeen(
        instant(object, "time"), villagerId(object), readPlace(object(object, "place")));
  }

  private static VillagerGone readVillagerGone(JsonObject object) {
    return new VillagerGone(instant(object, "time"), villagerId(object));
  }

  // The game looks a villager up by its UUID.
  private static String villagerId(JsonObject object) {
    final String id = string(object, "villager_id");
    try {
      UUID.fromString(id);
      return id;
    } catch (IllegalArgumentException exception) {
      throw new JsonParseException("villager_id is not a UUID", exception);
    }
  }

  private static TradeOffer readTradeOffer(JsonObject object) {
    return new TradeOffer(
        list(object, "costs", JournalFile::readTradeItem),
        readTradeItem(object(object, "gives")),
        list(object, "enchantments", JournalFile::readEnchantment),
        countField(object, "uses"),
        countField(object, "max_uses"),
        optionalBoolean(object, "sold_out")
            .orElseThrow(() -> new JsonParseException("sold_out is missing")));
  }

  private static TradeItem readTradeItem(JsonObject object) {
    final String id = string(object, "id");
    if (!IdFormat.isId(id)) {
      throw new JsonParseException("a trade item's id is not in the game's form");
    }
    return new TradeItem(id, countField(object, "count"));
  }

  private static TradeEnchantment readEnchantment(JsonObject object) {
    return new TradeEnchantment(string(object, "id"), countField(object, "level"));
  }

  private static int countField(JsonObject object, String name) {
    final int count = integer(object, name);
    if (count < 0) {
      throw new JsonParseException(name + " is below 0");
    }
    return count;
  }

  private static List<Place> readPlaces(JsonObject object) {
    final List<Place> places = list(object, "places", JournalFile::readPlace);
    if (places.isEmpty()) {
      throw new JsonParseException("places is empty");
    }
    return places;
  }

  private static Place readPlace(JsonObject object) {
    return new Place(
        string(object, "dimension"),
        integer(object, "x"),
        integer(object, "y"),
        integer(object, "z"));
  }

  // Items written by an older game are upgraded; items from a newer one are kept as they are.
  private static List<StoredItem> readItems(
      JsonObject object, int dataVersion, ItemVersions items) {
    final List<StoredItem> read = new ArrayList<>();
    for (JsonElement element : array(object, "items")) {
      final JsonObject item = asObject(element, "items");
      string(item, "id");
      final JsonObject current =
          dataVersion < items.current() ? items.upgrade(item, dataVersion) : item;
      read.add(new StoredItem(current.toString()));
    }
    return read;
  }

  private static <T> List<T> list(JsonObject object, String name, Function<JsonObject, T> reader) {
    final List<T> values = new ArrayList<>();
    for (JsonElement element : array(object, name)) {
      values.add(reader.apply(asObject(element, name)));
    }
    return values;
  }

  private static <T> List<T> optionalList(
      JsonObject object, String name, Function<JsonObject, T> reader) {
    return object.has(name) ? list(object, name, reader) : List.of();
  }

  private static JsonArray array(JsonObject object, String name) {
    final JsonElement value = object.get(name);
    if (value == null || !value.isJsonArray()) {
      throw new JsonParseException(name + " is not a list");
    }
    return value.getAsJsonArray();
  }

  private static JsonObject object(JsonObject object, String name) {
    return asObject(object.get(name), name);
  }

  private static JsonObject asObject(JsonElement value, String name) {
    if (value == null || !value.isJsonObject()) {
      throw new JsonParseException(name + " is not an object");
    }
    return value.getAsJsonObject();
  }

  static String string(JsonObject object, String name) {
    return asString(object.get(name), name);
  }

  private static Optional<String> optionalString(JsonObject object, String name) {
    return object.has(name) ? Optional.of(string(object, name)) : Optional.empty();
  }

  private static Optional<Boolean> optionalBoolean(JsonObject object, String name) {
    if (!object.has(name)) {
      return Optional.empty();
    }
    final JsonElement value = object.get(name);
    if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
      throw new JsonParseException(name + " is not true or false");
    }
    return Optional.of(value.getAsBoolean());
  }

  private static String asString(JsonElement value, String name) {
    if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
      throw new JsonParseException(name + " is not a string");
    }
    return value.getAsString();
  }

  private static int integer(JsonObject object, String name) {
    final JsonElement value = object.get(name);
    if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
      throw new JsonParseException(name + " is not a number");
    }
    final JsonPrimitive primitive = value.getAsJsonPrimitive();
    final double number = primitive.getAsDouble();
    final boolean isInt =
        number == Math.rint(number) && number >= Integer.MIN_VALUE && number <= Integer.MAX_VALUE;
    if (!isInt) {
      throw new JsonParseException(name + " is not a whole number");
    }
    return (int) number;
  }

  static Instant instant(JsonObject object, String name) {
    try {
      return Instant.parse(string(object, name));
    } catch (DateTimeParseException exception) {
      throw new JsonParseException(name + " is not a time");
    }
  }
}
