package ai.mcbi.account;

import ai.mcbi.Mcbi;
import ai.mcbi.journal.ReplacedFile;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Optional;
import java.util.Set;

// .mcbi/accounts/<device_id>.json in the player's home folder, one for each Minecraft installation.
// Holds the token, so neither the file's text nor the token is logged.
public final class AccountFile {
  private static final Set<PosixFilePermission> OWNER_ONLY_FOLDER =
      PosixFilePermissions.fromString("rwx------");
  private static final Set<PosixFilePermission> OWNER_ONLY_FILE =
      PosixFilePermissions.fromString("rw-------");

  private AccountFile() {}

  public static Path path(Path homeFolder, String deviceId) {
    return homeFolder.resolve(".mcbi").resolve("accounts").resolve(deviceId + ".json");
  }

  // NONE when the file is missing, and also, with a warning, when it cannot be read or is broken.
  public static SavedAccount read(Path path) {
    if (Files.notExists(path)) {
      return SavedAccount.NONE;
    }
    try {
      return readUnlessBroken(path).orElse(SavedAccount.NONE);
    } catch (IOException exception) {
      warnUnreadable(path, exception);
      return SavedAccount.NONE;
    }
  }

  // Empty, with a warning, when the file is broken.
  static Optional<SavedAccount> readUnlessBroken(Path path) throws IOException {
    final Optional<SavedAccount> saved = parse(path);
    if (saved.isEmpty()) {
      Mcbi.LOGGER.warn(
          "{} should be an object whose \"{}\" is true or false and whose \"{}\" and \"{}\" are"
              + " both present or both absent; signed out until the next sign-in",
          path,
          AccountJson.LINK_REQUIRED,
          AccountJson.TOKEN,
          AccountJson.HANDLE);
    }
    return saved;
  }

  static void warnUnreadable(Path path, IOException exception) {
    Mcbi.LOGGER.warn(
        "Could not read {}; signed out until the next sign-in: {}",
        path,
        exception.getClass().getSimpleName());
  }

  // False when the file could not be written; the reason is logged.
  public static boolean save(Path path, SavedAccount saved) {
    final var root = new JsonObject();
    saved
        .linkRequired()
        .ifPresent(isRequired -> root.addProperty(AccountJson.LINK_REQUIRED, isRequired));
    saved
        .credentials()
        .ifPresent(credentials -> {
          root.addProperty(AccountJson.TOKEN, credentials.token());
          root.addProperty(AccountJson.HANDLE, credentials.handle());
        });
    try {
      write(path, new GsonBuilder().setPrettyPrinting().create().toJson(root));
      return true;
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not write {}: {}", path, exception.toString());
      return false;
    }
  }

  // Only the player's computer account may open the file. Windows has no such permissions, so
  // there the file keeps the home folder's access rules.
  private static void write(Path path, String text) throws IOException {
    final Path folder = path.getParent();
    if (!path.getFileSystem().supportedFileAttributeViews().contains("posix")) {
      Files.createDirectories(folder);
      ReplacedFile.write(path, text);
      return;
    }
    createOwnerOnlyFolder(folder.getParent());
    createOwnerOnlyFolder(folder);
    ReplacedFile.write(path, text, PosixFilePermissions.asFileAttribute(OWNER_ONLY_FILE));
  }

  private static void createOwnerOnlyFolder(Path folder) throws IOException {
    Files.createDirectories(folder, PosixFilePermissions.asFileAttribute(OWNER_ONLY_FOLDER));
    // A folder that was already there keeps its own permissions.
    Files.setPosixFilePermissions(folder, OWNER_ONLY_FOLDER);
  }

  private static Optional<SavedAccount> parse(Path path) throws IOException {
    final JsonElement root;
    try {
      root = JsonParser.parseString(Files.readString(path));
    } catch (JsonParseException | CharacterCodingException exception) {
      return Optional.empty();
    }
    if (!root.isJsonObject()) {
      return Optional.empty();
    }
    final JsonObject object = root.getAsJsonObject();
    final boolean hasLinkRequired = object.has(AccountJson.LINK_REQUIRED);
    final Optional<Boolean> linkRequired = AccountJson.linkRequired(object);
    final boolean hasCredentials = object.has(AccountJson.TOKEN) || object.has(AccountJson.HANDLE);
    final Optional<Credentials> credentials = AccountJson.credentials(object);
    if ((hasLinkRequired && linkRequired.isEmpty()) || (hasCredentials && credentials.isEmpty())) {
      return Optional.empty();
    }
    return Optional.of(new SavedAccount(linkRequired, credentials));
  }
}
