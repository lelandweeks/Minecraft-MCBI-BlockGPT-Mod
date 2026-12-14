package ai.mcbi.account;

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

// config/mcbi-account.json. Holds the token, so neither the file's text nor the token is logged.
public final class AccountFile {
  public static final String NAME = "mcbi-account.json";

  private AccountFile() {}

  // NONE when the file is missing, and also, with a warning, when it cannot be read or is broken.
  public static SavedAccount read(Path path) {
    if (Files.notExists(path)) {
      return SavedAccount.NONE;
    }
    try {
      final Optional<SavedAccount> saved = parse(Files.readString(path));
      if (saved.isEmpty()) {
        Mcbi.LOGGER.warn(
            "{} should be an object whose \"{}\" is true or false and whose \"{}\" and \"{}\" are"
                + " both present or both absent; signed out until the next sign-in",
            path,
            AccountJson.ACCOUNTS_REQUIRED,
            AccountJson.TOKEN,
            AccountJson.HANDLE);
      }
      return saved.orElse(SavedAccount.NONE);
    } catch (IOException | JsonParseException exception) {
      Mcbi.LOGGER.warn(
          "Could not read {}; signed out until the next sign-in: {}",
          path,
          exception.getClass().getSimpleName());
      return SavedAccount.NONE;
    }
  }

  // False when the file could not be written; the reason is logged.
  public static boolean save(Path path, SavedAccount saved) {
    final var root = new JsonObject();
    saved
        .accountsRequired()
        .ifPresent(isRequired -> root.addProperty(AccountJson.ACCOUNTS_REQUIRED, isRequired));
    saved
        .credentials()
        .ifPresent(credentials -> {
          root.addProperty(AccountJson.TOKEN, credentials.token());
          root.addProperty(AccountJson.HANDLE, credentials.handle());
        });
    try {
      Files.createDirectories(path.getParent());
      Files.writeString(path, new GsonBuilder().setPrettyPrinting().create().toJson(root));
      return true;
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not write {}: {}", path, exception.toString());
      return false;
    }
  }

  private static Optional<SavedAccount> parse(String text) {
    final JsonElement root = JsonParser.parseString(text);
    if (!root.isJsonObject()) {
      return Optional.empty();
    }
    final JsonObject object = root.getAsJsonObject();
    final boolean hasAccountsRequired = object.has(AccountJson.ACCOUNTS_REQUIRED);
    final Optional<Boolean> accountsRequired = AccountJson.accountsRequired(object);
    final boolean hasCredentials = object.has(AccountJson.TOKEN) || object.has(AccountJson.HANDLE);
    final Optional<Credentials> credentials = AccountJson.credentials(object);
    if ((hasAccountsRequired && accountsRequired.isEmpty())
        || (hasCredentials && credentials.isEmpty())) {
      return Optional.empty();
    }
    return Optional.of(new SavedAccount(accountsRequired, credentials));
  }
}
