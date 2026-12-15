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
  private static final String SHARE_WORLD_DETAILS = "share_world_details";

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
    root.addProperty(SHARE_WORLD_DETAILS, config.isSharingWorldDetails());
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
    final Optional<Boolean> isSharingWorldDetails =
        booleanSetting(settings, SHARE_WORLD_DETAILS, Config.DEFAULT.isSharingWorldDetails());
    if (isJournalEnabled.isEmpty()
        || structureStackCorner.isEmpty()
        || isStructureStackShown.isEmpty()
        || isSharingWorldDetails.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(
        new Config(
            isJournalEnabled.get(),
            structureStackCorner.get(),
            isStructureStackShown.get(),
            isSharingWorldDetails.get()));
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
        "{} should be an object whose \"{}\", \"{}\" and \"{}\" are true or false and whose \"{}\""
            + " is lower_left, lower_right, upper_left or upper_right",
        path,
        JOURNAL_ENABLED,
        STRUCTURE_STACK_SHOWN,
        SHARE_WORLD_DETAILS,
        STRUCTURE_STACK_CORNER);
  }
}
