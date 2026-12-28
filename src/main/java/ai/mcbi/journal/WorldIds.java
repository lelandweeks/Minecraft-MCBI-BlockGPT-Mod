package ai.mcbi.journal;

import static ai.mcbi.net.JsonFields.parseObject;
import static ai.mcbi.net.JsonFields.stringField;

import ai.mcbi.Mcbi;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

// This computer's id and the ids of single-player worlds, in the two files docs/journal-format.md
// describes; change both together. Client thread until a JournalStore has it, then journal thread
// only.
public final class WorldIds {
  // Inside the game folder.
  public static final Path COMPUTER_FILE = Path.of("mcbi", "computer.json");

  // Inside a world's save folder.
  public static final Path WORLD_FILE = Path.of("mcbi", "world.json");

  private static final int SCHEMA_VERSION = 1;
  private static final Pattern ID = Pattern.compile("[0-9a-f-]{36}");

  private final Path gameFolder;
  private final Path computerFile;
  // Empty until first read.
  private Optional<Computer> computer = Optional.empty();

  public WorldIds(Path gameFolder) {
    this.gameFolder = gameFolder.toAbsolutePath().normalize();
    this.computerFile = this.gameFolder.resolve(COMPUTER_FILE);
  }

  // Empty when the id could not be read or saved; the reason is logged.
  public Optional<String> deviceId() {
    try {
      return Optional.of(computer().deviceId());
    } catch (IOException exception) {
      warn(exception);
      return Optional.empty();
    }
  }

  // Empty when the id could not be read or saved; the reason is logged.
  public Optional<String> worldId(WorldSource source) {
    return switch (source) {
      case WorldSource.Server server ->
          Optional.of(WorldKey.serverId(server.address(), server.historyNumber()));
      case WorldSource.Realm realm ->
          Optional.of(WorldKey.realmId(realm.id(), realm.historyNumber()));
      case WorldSource.Save save -> saveId(save.folder().toAbsolutePath().normalize());
    };
  }

  private Optional<String> saveId(Path folder) {
    try {
      final Optional<String> held = readSaveId(folder);
      final boolean keepsId = held.isPresent() && !isCopy(held.get(), folder);
      final String id = keepsId ? held.get() : UUID.randomUUID().toString();
      if (!keepsId) {
        writeSaveId(folder, id);
      }
      if (!folder.equals(computer().saves().get(id))) {
        saveComputer(computer().withSave(id, folder));
      }
      return Optional.of(id);
    } catch (IOException exception) {
      warn(exception);
      return Optional.empty();
    }
  }

  // The world was opened here before in another folder, and that folder still holds it. When that
  // folder no longer does, the world was moved.
  private boolean isCopy(String id, Path folder) throws IOException {
    final Path original = computer().saves().get(id);
    return original != null
        && readSaveId(original).equals(Optional.of(id))
        && !Files.isSameFile(original, folder);
  }

  private static Optional<String> readSaveId(Path folder) throws IOException {
    final Path path = folder.resolve(WORLD_FILE);
    if (Files.notExists(path)) {
      return Optional.empty();
    }
    return parseObject(Files.readString(path)).flatMap(root -> id(root, "world_id"));
  }

  private static void writeSaveId(Path folder, String id) throws IOException {
    final var root = new JsonObject();
    root.addProperty("schema_version", SCHEMA_VERSION);
    root.addProperty("world_id", id);
    write(folder.resolve(WORLD_FILE), root);
  }

  private Computer computer() throws IOException {
    if (computer.isEmpty()) {
      final Optional<Computer> read = readComputer();
      if (read.isEmpty() || isCopy(read.get())) {
        // The worlds stay, so that a world copied with the game folder is known as a copy.
        saveComputer(
            new Computer(
                UUID.randomUUID().toString(),
                Optional.of(gameFolder),
                read.map(Computer::saves).orElse(Map.of())));
      } else {
        computer = read;
        keepGameFolder(read.get());
      }
    }
    return computer.orElseThrow();
  }

  // The file was made in another game folder, and that folder still holds the same id. When it no
  // longer does, the game folder was moved.
  private boolean isCopy(Computer read) {
    if (read.gameFolder().isEmpty()) {
      return false;
    }
    final Path original = read.gameFolder().get();
    final Path originalFile = original.resolve(COMPUTER_FILE);
    try {
      return Files.exists(originalFile)
          && parseObject(Files.readString(originalFile))
              .flatMap(root -> id(root, "device_id"))
              .equals(Optional.of(read.deviceId()))
          && !Files.isSameFile(original, gameFolder);
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not read {}: {}", originalFile, exception.toString());
      return false;
    }
  }

  // The id is known already, so it is used also when the file cannot be written.
  private void keepGameFolder(Computer read) {
    if (read.gameFolder().equals(Optional.of(gameFolder))) {
      return;
    }
    try {
      saveComputer(new Computer(read.deviceId(), Optional.of(gameFolder), read.saves()));
    } catch (IOException exception) {
      warn(exception);
    }
  }

  private Optional<Computer> readComputer() throws IOException {
    if (Files.notExists(computerFile)) {
      return Optional.empty();
    }
    final Optional<Computer> read =
        parseObject(Files.readString(computerFile)).flatMap(WorldIds::parseComputer);
    if (read.isEmpty()) {
      Mcbi.LOGGER.warn("{} cannot be read, so this computer gets a new id", computerFile);
    }
    return read;
  }

  private static Optional<Computer> parseComputer(JsonObject root) {
    final Optional<String> deviceId = id(root, "device_id");
    final JsonElement worlds = root.get("worlds");
    if (deviceId.isEmpty() || worlds == null || !worlds.isJsonArray()) {
      return Optional.empty();
    }
    final Map<String, Path> saves = new LinkedHashMap<>();
    for (JsonElement element : worlds.getAsJsonArray()) {
      final Optional<JsonObject> world =
          element.isJsonObject() ? Optional.of(element.getAsJsonObject()) : Optional.empty();
      final Optional<String> id = world.flatMap(object -> id(object, "world_id"));
      final Optional<Path> folder =
          world.flatMap(object -> stringField(object, "folder")).flatMap(WorldIds::path);
      if (id.isEmpty() || folder.isEmpty()) {
        return Optional.empty();
      }
      saves.put(id.get(), folder.get());
    }
    // Missing in a file from version 0.2.0.
    final Optional<Path> gameFolder = stringField(root, "game_folder").flatMap(WorldIds::path);
    return Optional.of(new Computer(deviceId.get(), gameFolder, saves));
  }

  private void saveComputer(Computer changed) throws IOException {
    final var worlds = new JsonArray();
    changed
        .saves()
        .forEach((id, folder) -> {
          final var world = new JsonObject();
          world.addProperty("world_id", id);
          world.addProperty("folder", folder.toString());
          worlds.add(world);
        });
    final var root = new JsonObject();
    root.addProperty("schema_version", SCHEMA_VERSION);
    root.addProperty("device_id", changed.deviceId());
    changed.gameFolder().ifPresent(folder -> root.addProperty("game_folder", folder.toString()));
    root.add("worlds", worlds);
    write(computerFile, root);
    computer = Optional.of(changed);
  }

  private static void write(Path path, JsonObject root) throws IOException {
    Files.createDirectories(path.getParent());
    ReplacedFile.write(path, new GsonBuilder().setPrettyPrinting().create().toJson(root));
  }

  private static Optional<String> id(JsonObject object, String name) {
    return stringField(object, name).filter(id -> ID.matcher(id).matches());
  }

  private static Optional<Path> path(String text) {
    try {
      return Optional.of(Path.of(text));
    } catch (InvalidPathException exception) {
      return Optional.empty();
    }
  }

  private static void warn(IOException exception) {
    Mcbi.LOGGER.warn(
        "Could not read or save the ids of this computer and its worlds: {}", exception.toString());
  }

  // gameFolder is the one the id was last used in. saves holds the save folder each world was last
  // opened in, by world id.
  private record Computer(String deviceId, Optional<Path> gameFolder, Map<String, Path> saves) {
    Computer {
      saves = Map.copyOf(saves);
    }

    Computer withSave(String id, Path folder) {
      final Map<String, Path> changed = new LinkedHashMap<>(saves);
      changed.put(id, folder);
      return new Computer(deviceId, gameFolder, changed);
    }
  }
}
