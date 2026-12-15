package ai.mcbi.places;

import static ai.mcbi.net.JsonFields.parseObject;
import static ai.mcbi.net.JsonFields.stringField;
import static ai.mcbi.net.JsonFields.wholeNumberField;

import ai.mcbi.Mcbi;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

// place_names.json in a world's journal folder, described in docs/journal-format.md; change both
// together.
public final class PlaceNamesFile {
  public static final String NAME = "place_names.json";
  private static final int SCHEMA_VERSION = 1;
  private static final String DIMENSION_TYPE = "dimension_type";
  private static final String TEMPORARY_SUFFIX = ".tmp";

  private PlaceNamesFile() {}

  // A missing or broken file holds no names. Empty when the disk fails, so a write that follows a
  // failed read does not replace a good file.
  public static Optional<SavedPlaceNames> read(Path folder) {
    final Path path = folder.resolve(NAME);
    if (Files.notExists(path)) {
      return Optional.of(SavedPlaceNames.NONE);
    }
    try {
      final Optional<SavedPlaceNames> saved =
          parseObject(Files.readString(path)).flatMap(PlaceNamesFile::parse);
      if (saved.isEmpty()) {
        Mcbi.LOGGER.warn("Ignoring {}: it is not a list of place names this mod can read", path);
      }
      return Optional.of(saved.orElse(SavedPlaceNames.NONE));
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not read {}: {}", path, exception.toString());
      return Optional.empty();
    }
  }

  // False when the file could not be written; the reason is logged. Does not create the folder: the
  // world may have been deleted since its names were asked for.
  public static boolean write(Path folder, SavedPlaceNames saved) {
    final var names = new JsonArray();
    saved
        .namesByPlace()
        .forEach((place, name) -> {
          final var object = new JsonObject();
          object.addProperty(DIMENSION_TYPE, place.dimensionType());
          object.addProperty("x", place.x());
          object.addProperty("z", place.z());
          name.writeTo(object);
          names.add(object);
        });
    final var root = new JsonObject();
    root.addProperty("schema_version", SCHEMA_VERSION);
    saved.lastRequest().ifPresent(time -> root.addProperty("last_request", time.toString()));
    root.add("names", names);
    final Path path = folder.resolve(NAME);
    final Path temporary = path.resolveSibling(NAME + TEMPORARY_SUFFIX);
    try {
      Files.writeString(temporary, new GsonBuilder().setPrettyPrinting().create().toJson(root));
      Files.move(
          temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      return true;
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not write {}: {}", path, exception.toString());
      return false;
    }
  }

  private static Optional<SavedPlaceNames> parse(JsonObject root) {
    final JsonElement names = root.get("names");
    if (wholeNumberField(root, "schema_version", SCHEMA_VERSION, SCHEMA_VERSION).isEmpty()
        || names == null
        || !names.isJsonArray()) {
      return Optional.empty();
    }
    final Optional<Instant> lastRequest =
        stringField(root, "last_request").flatMap(PlaceNamesFile::time);
    if (root.has("last_request") && lastRequest.isEmpty()) {
      return Optional.empty();
    }
    final Map<PlaceKey, PlaceName> namesByPlace = new HashMap<>();
    for (JsonElement element : names.getAsJsonArray()) {
      final Optional<JsonObject> object =
          element.isJsonObject() ? Optional.of(element.getAsJsonObject()) : Optional.empty();
      final Optional<PlaceKey> place = object.flatMap(PlaceNamesFile::place);
      final Optional<PlaceName> name = object.flatMap(PlaceName::read);
      if (place.isEmpty() || name.isEmpty()) {
        return Optional.empty();
      }
      namesByPlace.put(place.get(), name.get());
    }
    return Optional.of(new SavedPlaceNames(lastRequest, namesByPlace));
  }

  private static Optional<PlaceKey> place(JsonObject object) {
    final Optional<String> dimensionType = stringField(object, DIMENSION_TYPE);
    final Optional<Integer> x = wholeNumberField(object, "x", Integer.MIN_VALUE, Integer.MAX_VALUE);
    final Optional<Integer> z = wholeNumberField(object, "z", Integer.MIN_VALUE, Integer.MAX_VALUE);
    if (dimensionType.isEmpty() || x.isEmpty() || z.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(new PlaceKey(dimensionType.get(), x.get(), z.get()));
  }

  private static Optional<Instant> time(String text) {
    try {
      return Optional.of(Instant.parse(text));
    } catch (DateTimeParseException exception) {
      return Optional.empty();
    }
  }
}
