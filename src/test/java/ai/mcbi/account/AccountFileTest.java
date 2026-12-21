package ai.mcbi.account;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AccountFileTest {
  @TempDir Path folder;

  @Test
  void writtenAndReadBack() {
    final Path path = folder.resolve(AccountFile.NAME);
    final var saved =
        new SavedAccount(Optional.of(true), Optional.of(new Credentials("t0k3n_~.-", "steve")));

    AccountFile.save(path, saved);

    assertEquals(saved, AccountFile.read(path));
  }

  @Test
  void theSwitchAloneIsWrittenAndReadBack() {
    final Path path = folder.resolve(AccountFile.NAME);
    final var saved = new SavedAccount(Optional.of(false), Optional.empty());

    AccountFile.save(path, saved);

    assertEquals(saved, AccountFile.read(path));
  }

  @Test
  void aMissingFileMeansSignedOutWithNoSavedAnswer() {
    assertEquals(SavedAccount.NONE, AccountFile.read(folder.resolve(AccountFile.NAME)));
  }

  @Test
  void aBrokenFileMeansSignedOut() throws IOException {
    assertEquals(SavedAccount.NONE, read("{\"token\": \"abc\", \"handle\": "));
    assertEquals(SavedAccount.NONE, read("[\"abc\", \"steve\"]"));
    assertEquals(SavedAccount.NONE, read("{\"token\": \"abc\"}"));
    assertEquals(SavedAccount.NONE, read("{\"token\": 12, \"handle\": \"steve\"}"));
    assertEquals(SavedAccount.NONE, read("{\"token\": \"a\\nb\", \"handle\": \"steve\"}"));
    assertEquals(SavedAccount.NONE, read("{\"token\": \"abc\", \"handle\": \"\"}"));
    assertEquals(
        SavedAccount.NONE,
        read("{\"mod_features_need_link\": \"yes\", \"token\": \"abc\", \"handle\": \"steve\"}"));
  }

  @Test
  void anEmptyObjectMeansSignedOutWithNoSavedAnswer() throws IOException {
    assertEquals(SavedAccount.NONE, read("{}"));
  }

  private SavedAccount read(String text) throws IOException {
    final Path path = folder.resolve(AccountFile.NAME);
    Files.writeString(path, text);
    return AccountFile.read(path);
  }
}
