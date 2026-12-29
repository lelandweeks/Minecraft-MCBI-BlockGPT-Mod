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
  private static final String STRUCTURE_STACK_CORNER = "structure_stack_corner";
  private static final String STRUCTURE_STACK_SHOWN = "structure_stack_shown";
  private static final String WORLD_HISTORY = "world_history";
  private static final String DEATH_LINE_SHOWN = "death_line_shown";
  private static final String STRUCTURE_STACK_SHOWN_ON_SERVERS = "structure_stack_shown_on_servers";

  private ConfigFile() {}

  public static Config load(Path path) {
    if (Files.notExists(path)) {
      save(path, Config.DEFAULT);
      return Config.DEFAULT;
    }
    return read(path).orElse(Config.DEFAULT);
  }

  // Empty when the file is missing, cannot be read or is invalid. Unlike load, never writes it.
  public static Optional<Config> read(Path path) {
    if (Files.notExists(path)) {
      return Optional.empty();
    }
    try {
      final Optional<Config> config = parse(Files.readString(path));
      if (config.isEmpty()) {
        warnInvalid(path);
      }
      return config;
    } catch (IOException | JsonParseException exception) {
      Mcbi.LOGGER.warn("Could not read {}: {}", path, exception.toString());
      return Optional.empty();
    }
  }

  // False when the file could not be written; the reason is logged.
  public static boolean save(Path path, Config config) {
    final var root = new JsonObject();
    root.addProperty(JOURNAL_ENABLED, config.isJournalEnabled());
    root.addProperty(STRUCTURE_STACK_CORNER, config.structureStackCorner().configName());
    root.addProperty(STRUCTURE_STACK_SHOWN, config.isStructureStackShown());
    root.addProperty(WORLD_HISTORY, config.isWorldHistoryOn());
    root.addProperty(DEATH_LINE_SHOWN, config.isDeathLineShown());
    root.addProperty(STRUCTURE_STACK_SHOWN_ON_SERVERS, config.isStructureStackShownOnServers());
    try {
      Files.createDirectories(path.getParent());
      Files.writeString(path, new GsonBuilder().setPrettyPrinting().create().toJson(root));
      return true;
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not write {}: {}", path, exception.toString());
      return false;
    }
  }

  private static Optional<Config> parse(String text) {
    final JsonElement root = JsonParser.parseString(text);
    if (!root.isJsonObject()) {
      return Optional.empty();
    }
    final JsonObject settings = root.getAsJsonObject();
    final Optional<Boolean> isJournalEnabled =
        booleanSetting(settings, JOURNAL_ENABLED, Config.DEFAULT.isJournalEnabled());
    final Optional<Corner> structureStackCorner = structureStackCorner(settings);
    final Optional<Boolean> isStructureStackShown =
        booleanSetting(settings, STRUCTURE_STACK_SHOWN, Config.DEFAULT.isStructureStackShown());
    final Optional<Boolean> isWorldHistoryOn =
        booleanSetting(settings, WORLD_HISTORY, Config.DEFAULT.isWorldHistoryOn());
    final Optional<Boolean> isDeathLineShown =
        booleanSetting(settings, DEATH_LINE_SHOWN, Config.DEFAULT.isDeathLineShown());
    final Optional<Boolean> isStructureStackShownOnServers =
        booleanSetting(
            settings,
            STRUCTURE_STACK_SHOWN_ON_SERVERS,
            Config.DEFAULT.isStructureStackShownOnServers());
    if (isJournalEnabled.isEmpty()
        || structureStackCorner.isEmpty()
        || isStructureStackShown.isEmpty()
        || isWorldHistoryOn.isEmpty()
        || isDeathLineShown.isEmpty()
        || isStructureStackShownOnServers.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(
        new Config(
            isJournalEnabled.get(),
            structureStackCorner.get(),
            isStructureStackShown.get(),
            isWorldHistoryOn.get(),
            isDeathLineShown.get(),
            isStructureStackShownOnServers.get()));
  }

  // A missing setting takes its default; one of the wrong type makes the whole file invalid.
  private static Optional<Boolean> booleanSetting(
      JsonObject settings, String name, boolean defaultValue) {
    final JsonElement value = settings.get(name);
    if (value == null) {
      return Optional.of(defaultValue);
    }
    final boolean isBoolean = value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean();
    return isBoolean ? Optional.of(value.getAsBoolean()) : Optional.empty();
  }

  private static Optional<Corner> structureStackCorner(JsonObject settings) {
    final JsonElement value = settings.get(STRUCTURE_STACK_CORNER);
    if (value == null) {
      return Optional.of(Config.DEFAULT.structureStackCorner());
    }
    final boolean isString = value.isJsonPrimitive() && value.getAsJsonPrimitive().isString();
    return isString ? Corner.fromConfigName(value.getAsString()) : Optional.empty();
  }

  private static void warnInvalid(Path path) {
    Mcbi.LOGGER.warn(
        "{} should be an object whose \"{}\", \"{}\", \"{}\", \"{}\" and \"{}\" are true or false and whose \"{}\""
            + " is lower_left, lower_right, upper_left or upper_right",
        path,
        JOURNAL_ENABLED,
        STRUCTURE_STACK_SHOWN,
        WORLD_HISTORY,
        DEATH_LINE_SHOWN,
        STRUCTURE_STACK_SHOWN_ON_SERVERS,
        STRUCTURE_STACK_CORNER);
  }
}
