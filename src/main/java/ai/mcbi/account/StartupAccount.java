package ai.mcbi.account;

import ai.mcbi.Mcbi;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

// Reads the account the game starts with. Version 0.2.0 kept it in config/mcbi-account.json, which
// is moved to the account file and never written to.
public final class StartupAccount {
  public static final String OLD_NAME = "mcbi-account.json";

  private StartupAccount() {}

  // path is empty when this computer's id is not known.
  public static SavedAccount load(Optional<Path> path, Path oldPath) {
    if (Files.notExists(oldPath)) {
      return path.map(AccountFile::read).orElse(SavedAccount.NONE);
    }
    if (path.isPresent() && Files.exists(path.get())) {
      delete(oldPath);
      return AccountFile.read(path.get());
    }
    return move(oldPath, path);
  }

  private static SavedAccount move(Path oldPath, Optional<Path> path) {
    final Optional<SavedAccount> old;
    try {
      old = AccountFile.readUnlessBroken(oldPath);
    } catch (IOException exception) {
      AccountFile.warnUnreadable(oldPath, exception);
      return SavedAccount.NONE;
    }
    if (old.isEmpty()) {
      delete(oldPath);
      return SavedAccount.NONE;
    }
    if (path.isPresent() && AccountFile.save(path.get(), old.get())) {
      delete(oldPath);
    } else {
      Mcbi.LOGGER.warn(
          "Could not move the sign-in out of {}; using it from there until the game closes",
          oldPath);
    }
    return old.get();
  }

  private static void delete(Path oldPath) {
    try {
      Files.delete(oldPath);
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not delete {}: {}", oldPath, exception.toString());
    }
  }
}
