package ai.mcbi.journal;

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
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

// The format is described in docs/journal-format.md; change both together.
public final class JournalFile {
  public static final int SCHEMA_VERSION = 1;

  private JournalFile() {}

  public static String write(Journal journal) {
    final var root = new JsonObject();
    root.addProperty("schema_version", SCHEMA_VERSION);
    root.add("chunks", arrayOf(journal.chunks(), JournalFile::chunk));
    root.add("structures", arrayOf(journal.structures(), JournalFile::structure));
    root.add("deaths", arrayOf(journal.deaths(), JournalFile::death));
    root.add("portal_trips", arrayOf(journal.portalTrips(), JournalFile::portalTrip));
    root.add("containers", arrayOf(journal.containers(), JournalFile::container));
    journal.enderChest().ifPresent(items -> root.add("ender_chest", enderChest(items)));
    return new GsonBuilder().setPrettyPrinting().create().toJson(root);
  }

  public static JournalRead read(String text) {
    try {
      final JsonObject root = asObject(JsonParser.parseString(text), "the file");
      final int version = integer(root, "schema_version");
      if (version > SCHEMA_VERSION) {
        return new JournalRead.TooNew(version);
      }
      if (version < SCHEMA_VERSION) {
        return new JournalRead.Unreadable("unknown schema_version " + version);
      }
      return new JournalRead.Loaded(journal(root));
    } catch (JsonParseException exception) {
      return new JournalRead.Unreadable(exception.getMessage());
    }
  }

  private static <T> JsonArray arrayOf(List<T> values, Function<T, JsonObject> writer) {
    final var array = new JsonArray();
    for (T value : values) {
      array.add(writer.apply(value));
    }
    return array;
  }

  private static JsonObject chunk(ChunkVisit visit) {
    final var object = new JsonObject();
    object.addProperty("dimension", visit.dimension());
    object.addProperty("x", visit.x());
    object.addProperty("z", visit.z());
    final var biomes = new JsonArray();
    visit.biomes().forEach(biomes::add);
    object.add("biomes", biomes);
    return object;
  }

  private static JsonObject structure(StructureSighting sighting) {
    final var startChunk = new JsonObject();
    startChunk.addProperty("x", sighting.startChunkX());
    startChunk.addProperty("z", sighting.startChunkZ());
    final var object = new JsonObject();
    object.addProperty("id", sighting.id());
    object.addProperty("dimension", sighting.dimension());
    object.add("start_chunk", startChunk);
    object.add("box", box(sighting.box()));
    object.addProperty("first_seen", sighting.firstSeen().toString());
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

  private static JsonObject death(Death death) {
    final var object = new JsonObject();
    object.add("place", place(death.place()));
    object.addProperty("time", death.time().toString());
    return object;
  }

  private static JsonObject portalTrip(PortalTrip trip) {
    final var object = new JsonObject();
    object.add("from", place(trip.from()));
    object.add("to", place(trip.to()));
    return object;
  }

  private static JsonObject container(ContainerContents contents) {
    final var object = new JsonObject();
    object.add("places", arrayOf(contents.places(), JournalFile::place));
    contents.blockId().ifPresent(block -> object.addProperty("block", block));
    object.add("items", arrayOf(contents.items(), JournalFile::item));
    return object;
  }

  private static JsonObject enderChest(List<StoredItem> items) {
    final var object = new JsonObject();
    object.add("items", arrayOf(items, JournalFile::item));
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

  // Empty lists, a repair cost of 0 and a missing name are left out to keep the file small.
  private static JsonObject item(StoredItem item) {
    final var object = new JsonObject();
    object.addProperty("id", item.id());
    object.addProperty("count", item.count());
    if (!item.enchantments().isEmpty()) {
      object.add("enchantments", arrayOf(item.enchantments(), JournalFile::enchantment));
    }
    if (!item.storedEnchantments().isEmpty()) {
      object.add(
          "stored_enchantments", arrayOf(item.storedEnchantments(), JournalFile::enchantment));
    }
    if (item.repairCost() != 0) {
      object.addProperty("repair_cost", item.repairCost());
    }
    item.customName().ifPresent(name -> object.addProperty("custom_name", name));
    if (!item.contents().isEmpty()) {
      object.add("contents", arrayOf(item.contents(), JournalFile::item));
    }
    return object;
  }

  private static JsonObject enchantment(EnchantmentLevel enchantment) {
    final var object = new JsonObject();
    object.addProperty("id", enchantment.id());
    object.addProperty("level", enchantment.level());
    return object;
  }

  private static Journal journal(JsonObject root) {
    final var journal = new Journal();
    list(root, "chunks", JournalFile::readChunk).forEach(journal::addChunk);
    list(root, "structures", JournalFile::readStructure).forEach(journal::addStructure);
    list(root, "deaths", JournalFile::readDeath).forEach(journal::addDeath);
    list(root, "portal_trips", JournalFile::readPortalTrip).forEach(journal::addPortalTrip);
    list(root, "containers", JournalFile::readContainer).forEach(journal::putContainer);
    if (root.has("ender_chest")) {
      journal.putEnderChest(list(object(root, "ender_chest"), "items", JournalFile::readItem));
    }
    journal.markSaved();
    return journal;
  }

  private static ChunkVisit readChunk(JsonObject object) {
    final List<String> biomes = new ArrayList<>();
    for (JsonElement biome : array(object, "biomes")) {
      biomes.add(asString(biome, "biomes"));
    }
    return new ChunkVisit(
        string(object, "dimension"), integer(object, "x"), integer(object, "z"), biomes);
  }

  private static StructureSighting readStructure(JsonObject object) {
    final JsonObject startChunk = object(object, "start_chunk");
    return new StructureSighting(
        string(object, "id"),
        string(object, "dimension"),
        integer(startChunk, "x"),
        integer(startChunk, "z"),
        readBox(object(object, "box")),
        instant(object, "first_seen"));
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

  private static Death readDeath(JsonObject object) {
    return new Death(readPlace(object(object, "place")), instant(object, "time"));
  }

  private static PortalTrip readPortalTrip(JsonObject object) {
    return new PortalTrip(readPlace(object(object, "from")), readPlace(object(object, "to")));
  }

  private static ContainerContents readContainer(JsonObject object) {
    final List<Place> places = list(object, "places", JournalFile::readPlace);
    final Optional<String> block =
        places.isEmpty() ? Optional.empty() : Optional.of(string(object, "block"));
    return new ContainerContents(places, block, list(object, "items", JournalFile::readItem));
  }

  private static Place readPlace(JsonObject object) {
    return new Place(
        string(object, "dimension"),
        integer(object, "x"),
        integer(object, "y"),
        integer(object, "z"));
  }

  private static StoredItem readItem(JsonObject object) {
    final Optional<String> customName =
        object.has("custom_name") ? Optional.of(string(object, "custom_name")) : Optional.empty();
    final int repairCost = object.has("repair_cost") ? integer(object, "repair_cost") : 0;
    return new StoredItem(
        string(object, "id"),
        integer(object, "count"),
        optionalList(object, "enchantments", JournalFile::readEnchantment),
        optionalList(object, "stored_enchantments", JournalFile::readEnchantment),
        repairCost,
        customName,
        optionalList(object, "contents", JournalFile::readItem));
  }

  private static EnchantmentLevel readEnchantment(JsonObject object) {
    return new EnchantmentLevel(string(object, "id"), integer(object, "level"));
  }

  private static <T> List<T> optionalList(
      JsonObject object, String name, Function<JsonObject, T> reader) {
    return object.has(name) ? list(object, name, reader) : List.of();
  }

  private static <T> List<T> list(JsonObject object, String name, Function<JsonObject, T> reader) {
    final List<T> values = new ArrayList<>();
    for (JsonElement element : array(object, name)) {
      values.add(reader.apply(asObject(element, name)));
    }
    return values;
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

  private static String string(JsonObject object, String name) {
    return asString(object.get(name), name);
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

  private static Instant instant(JsonObject object, String name) {
    try {
      return Instant.parse(string(object, name));
    } catch (DateTimeParseException exception) {
      throw new JsonParseException(name + " is not a time");
    }
  }
}
