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

/** Reads config/mcbi.json, writing the default there the first time. */
public final class ConfigFile {
  public static final String NAME = "mcbi.json";
  private static final String CORNER = "corner";

  private ConfigFile() {}

  /**
   * The config in {@code path}; the default, with a warning in the log, for anything unreadable.
   */
  public static Config load(Path path) {
    if (Files.notExists(path)) {
      writeDefault(path);
      return Config.DEFAULT;
    }
    try {
      return parse(Files.readString(path)).orElseGet(() -> warnAndUseDefault(path));
    } catch (IOException | JsonParseException exception) {
      Mcbi.LOGGER.warn("Could not read {}: {}", path, exception.toString());
      return Config.DEFAULT;
    }
  }

  private static Optional<Config> parse(String text) {
    final JsonElement root = JsonParser.parseString(text);
    if (!root.isJsonObject()) {
      return Optional.empty();
    }
    final JsonElement corner = root.getAsJsonObject().get(CORNER);
    if (corner == null) {
      return Optional.of(Config.DEFAULT);
    }
    final boolean isString = corner.isJsonPrimitive() && corner.getAsJsonPrimitive().isString();
    return isString
        ? Corner.fromConfigName(corner.getAsString()).map(Config::new)
        : Optional.empty();
  }

  private static Config warnAndUseDefault(Path path) {
    Mcbi.LOGGER.warn(
        "{} should be an object whose \"{}\" is lower_left, lower_right, upper_left or upper_right;"
            + " using {}",
        path,
        CORNER,
        Config.DEFAULT.corner().configName());
    return Config.DEFAULT;
  }

  private static void writeDefault(Path path) {
    final var root = new JsonObject();
    root.addProperty(CORNER, Config.DEFAULT.corner().configName());
    try {
      Files.createDirectories(path.getParent());
      Files.writeString(path, new GsonBuilder().setPrettyPrinting().create().toJson(root));
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not write the default {}: {}", path, exception.toString());
    }
  }
}
