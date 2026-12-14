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

public final class ConfigFile {
  public static final String NAME = "mcbi.json";
  private static final String JOURNAL_ENABLED = "journal_enabled";

  private ConfigFile() {}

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

  private static void save(Path path, Config config) {
    final var root = new JsonObject();
    root.addProperty(JOURNAL_ENABLED, config.isJournalEnabled());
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
    return isJournalEnabled(root.getAsJsonObject()).map(Config::new);
  }

  // A missing setting takes its default; one of the wrong type makes the whole file invalid.
  private static Optional<Boolean> isJournalEnabled(JsonObject root) {
    final JsonElement value = root.get(JOURNAL_ENABLED);
    if (value == null) {
      return Optional.of(Config.DEFAULT.isJournalEnabled());
    }
    final boolean isBoolean = value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean();
    return isBoolean ? Optional.of(value.getAsBoolean()) : Optional.empty();
  }

  private static Config warnAndUseDefault(Path path) {
    Mcbi.LOGGER.warn(
        "{} should be an object whose \"{}\" is true or false; using the defaults",
        path,
        JOURNAL_ENABLED);
    return Config.DEFAULT;
  }
}
