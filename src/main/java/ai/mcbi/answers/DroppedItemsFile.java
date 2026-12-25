package ai.mcbi.answers;

import static ai.mcbi.net.JsonFields.arrayField;
import static ai.mcbi.net.JsonFields.objectField;
import static ai.mcbi.net.JsonFields.parseObject;
import static ai.mcbi.net.JsonFields.stringField;
import static ai.mcbi.net.JsonFields.wholeNumberField;

import ai.mcbi.Mcbi;
import ai.mcbi.journal.Place;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Reads and writes dropped_items.json, described in docs/journal-format.md.
public final class DroppedItemsFile {
  public static final String NAME = "dropped_items.json";
  private static final int SCHEMA_VERSION = 1;
  private static final String TEMPORARY_SUFFIX = ".tmp";

  private DroppedItemsFile() {}

  // Empty when the file is missing or broken.
  public static List<DeathItems> load(Path folder) {
    final Path file = folder.resolve(NAME);
    if (Files.notExists(file)) {
      return List.of();
    }
    try {
      return read(Files.readString(file));
    } catch (IOException | JsonParseException exception) {
      Mcbi.LOGGER.warn("Could not read {}: {}", file, exception.toString());
      return List.of();
    }
  }

  // Written beside the file and moved over it, so a crash never leaves half a file. Without items,
  // there is no file.
  public static void save(Path folder, List<DeathItems> deaths) {
    final Path file = folder.resolve(NAME);
    final Path temporary = folder.resolve(NAME + TEMPORARY_SUFFIX);
    try {
      if (deaths.isEmpty()) {
        Files.deleteIfExists(file);
        return;
      }
      Files.createDirectories(folder);
      Files.writeString(temporary, write(deaths));
      Files.move(
          temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not write {}: {}", file, exception.toString());
    }
  }

  static String write(List<DeathItems> deaths) {
    final var written = new JsonArray();
    for (DeathItems death : deaths) {
      final var items = new JsonArray();
      death.items().forEach((id, item) -> items.add(item(id, item)));
      final var object = new JsonObject();
      object.add("place", place(death.place()));
      object.add("items", items);
      written.add(object);
    }
    final var root = new JsonObject();
    root.addProperty("schema_version", SCHEMA_VERSION);
    root.add("deaths", written);
    return root.toString();
  }

  static List<DeathItems> read(String text) {
    final JsonObject root = parseObject(text).orElseThrow(() -> missing("the object"));
    wholeNumberField(root, "schema_version", SCHEMA_VERSION, SCHEMA_VERSION)
        .orElseThrow(() -> missing("schema_version"));
    final List<DeathItems> deaths = new ArrayList<>();
    for (JsonElement element : array(root, "deaths")) {
      final JsonObject death = object(element);
      final Map<UUID, DroppedItem> items = new HashMap<>();
      for (JsonElement item : array(death, "items")) {
        items.put(readId(object(item)), readItem(object(item)));
      }
      deaths.add(new DeathItems(readPlace(death), items));
    }
    return deaths;
  }

  private static JsonObject item(UUID id, DroppedItem item) {
    final var object = new JsonObject();
    object.addProperty("uuid", id.toString());
    object.addProperty("id", item.itemId());
    object.add("place", place(item.place()));
    object.addProperty("age", item.ageTicks());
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

  private static UUID readId(JsonObject item) {
    try {
      return UUID.fromString(string(item, "uuid"));
    } catch (IllegalArgumentException exception) {
      throw new JsonParseException("uuid is not a UUID", exception);
    }
  }

  private static DroppedItem readItem(JsonObject item) {
    return new DroppedItem(string(item, "id"), readPlace(item), wholeNumber(item, "age"));
  }

  private static Place readPlace(JsonObject parent) {
    final JsonObject place = objectField(parent, "place").orElseThrow(() -> missing("place"));
    return new Place(
        string(place, "dimension"),
        wholeNumber(place, "x"),
        wholeNumber(place, "y"),
        wholeNumber(place, "z"));
  }

  private static JsonObject object(JsonElement element) {
    if (!element.isJsonObject()) {
      throw missing("an object");
    }
    return element.getAsJsonObject();
  }

  private static JsonArray array(JsonObject object, String name) {
    return arrayField(object, name).orElseThrow(() -> missing(name));
  }

  private static String string(JsonObject object, String name) {
    return stringField(object, name).orElseThrow(() -> missing(name));
  }

  private static int wholeNumber(JsonObject object, String name) {
    return wholeNumberField(object, name, Integer.MIN_VALUE, Integer.MAX_VALUE)
        .orElseThrow(() -> missing(name));
  }

  private static JsonParseException missing(String name) {
    return new JsonParseException(name + " is missing or of another type");
  }
}
