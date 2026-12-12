package ai.mcbi.config;

import ai.mcbi.Mcbi;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/** Reads and writes config/mcbi.json, writing the default there the first time. */
public final class ConfigFile {
  public static final String NAME = "mcbi.json";
  private static final String CORNER = "corner";
  private static final String STRUCTURE_STACK_SHOWN = "structure_stack_shown";

  private ConfigFile() {}

  /**
   * The config in {@code path}; the default, with a warning in the log, for anything unreadable.
   */
  public static Config load(Path path) {
    if (Files.notExists(path)) {
      save(path, Config.DEFAULT);
      return Config.DEFAULT;
    }
    try {
      return parse(Files.readString(path)).orElseGet(() -> warnAndUseDefault(path));
    } catch (IOException | JsonParseException exception) {
      Mcbi.LOGGER.warn("Could not read {}: {}", path, exception.toString());
      return Config.DEFAULT;
    }
  }

  public static void save(Path path, Config config) {
    final var root = new JsonObject();
    root.addProperty(CORNER, config.corner().configName());
    root.addProperty(STRUCTURE_STACK_SHOWN, config.isStructureStackShown());
    try {
      Files.createDirectories(path.getParent());
      Files.writeString(path, new GsonBuilder().setPrettyPrinting().create().toJson(root));
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not write {}: {}", path, exception.toString());
    }
  }

  private static Optional<Config> parse(String text) {
    final JsonElement root = JsonParser.parseString(text);
    if (!root.isJsonObject()) {
      return Optional.empty();
    }
    final Optional<Corner> corner = corner(root.getAsJsonObject());
    final Optional<Boolean> isShown = isStructureStackShown(root.getAsJsonObject());
    if (corner.isEmpty() || isShown.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(new Config(corner.get(), isShown.get()));
  }

  // A missing setting takes its default; one of the wrong type makes the whole file invalid.
  private static Optional<Corner> corner(JsonObject root) {
    final JsonElement value = root.get(CORNER);
    if (value == null) {
      return Optional.of(Config.DEFAULT.corner());
    }
    final boolean isString = value.isJsonPrimitive() && value.getAsJsonPrimitive().isString();
    return isString ? Corner.fromConfigName(value.getAsString()) : Optional.empty();
  }

  private static Optional<Boolean> isStructureStackShown(JsonObject root) {
    final JsonElement value = root.get(STRUCTURE_STACK_SHOWN);
    if (value == null) {
      return Optional.of(Config.DEFAULT.isStructureStackShown());
    }
    final boolean isBoolean = value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean();
    return isBoolean ? Optional.of(value.getAsBoolean()) : Optional.empty();
  }

  private static Config warnAndUseDefault(Path path) {
    Mcbi.LOGGER.warn(
        "{} should be an object whose \"{}\" is lower_left, lower_right, upper_left or upper_right"
            + " and whose \"{}\" is true or false; using the defaults",
        path,
        CORNER,
        STRUCTURE_STACK_SHOWN);
    return Config.DEFAULT;
  }
}
