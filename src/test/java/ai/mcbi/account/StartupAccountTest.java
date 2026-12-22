package ai.mcbi.account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StartupAccountTest {
  private static final String OLD_TEXT =
      "{\"mod_features_need_link\": true, \"token\": \"old-token\", \"handle\": \"steve\"}";
  private static final SavedAccount OLD_ACCOUNT =
      new SavedAccount(Optional.of(true), Optional.of(new Credentials("old-token", "steve")));
  private static final SavedAccount NEW_ACCOUNT =
      new SavedAccount(Optional.of(false), Optional.of(new Credentials("new-token", "alex")));

  @TempDir Path home;

  private Path path;
  private Path oldPath;

  @BeforeEach
  void makeConfigFolder() throws IOException {
    path = AccountFile.path(home, "device-1");
    oldPath = Files.createDirectory(home.resolve("config")).resolve(StartupAccount.OLD_NAME);
  }

  @Test
  void withoutAnOldFileTheAccountFileIsRead() {
    assertEquals(SavedAccount.NONE, load());

    AccountFile.save(path, NEW_ACCOUNT);

    assertEquals(NEW_ACCOUNT, load());
  }

  @Test
  void theOldFileIsMoved() throws IOException {
    Files.writeString(oldPath, OLD_TEXT);

    assertEquals(OLD_ACCOUNT, load());

    assertFalse(Files.exists(oldPath));
    assertEquals(OLD_ACCOUNT, load());
  }

  @Test
  void anAccountFileAlreadyThereIsKeptAndTheOldFileDeleted() throws IOException {
    AccountFile.save(path, NEW_ACCOUNT);
    Files.writeString(oldPath, OLD_TEXT);

    assertEquals(NEW_ACCOUNT, load());

    assertFalse(Files.exists(oldPath));
    assertEquals(NEW_ACCOUNT, AccountFile.read(path));
  }

  @Test
  void theOldFileStaysAndIsUsedWhenItCannotBeMoved() throws IOException {
    Files.writeString(oldPath, OLD_TEXT);
    Files.createFile(home.resolve(".mcbi"));

    assertEquals(OLD_ACCOUNT, load());
    assertEquals(OLD_ACCOUNT, StartupAccount.load(Optional.empty(), oldPath));

    assertEquals(OLD_TEXT, Files.readString(oldPath));
  }

  @Test
  void aBrokenOldFileIsDeletedAndMeansSignedOut() throws IOException {
    Files.writeString(oldPath, "{\"token\": \"old-token\"");

    assertEquals(SavedAccount.NONE, load());

    assertFalse(Files.exists(oldPath));
    assertFalse(Files.exists(path));
  }

  private SavedAccount load() {
    return StartupAccount.load(Optional.of(path), oldPath);
  }
}
