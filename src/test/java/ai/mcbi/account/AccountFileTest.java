package ai.mcbi.account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AccountFileTest {
  private static final SavedAccount SIGNED_IN =
      new SavedAccount(Optional.of(true), Optional.of(new Credentials("t0k3n_~.-", "steve")));

  @TempDir Path home;

  @Test
  void writtenAndReadBack() {
    assertTrue(AccountFile.save(path("device-1"), SIGNED_IN));

    assertEquals(SIGNED_IN, AccountFile.read(path("device-1")));
  }

  @Test
  void theSwitchAloneIsWrittenAndReadBack() {
    final var saved = new SavedAccount(Optional.of(false), Optional.empty());

    AccountFile.save(path("device-1"), saved);

    assertEquals(saved, AccountFile.read(path("device-1")));
  }

  @Test
  void aMissingFileMeansSignedOutWithNoSavedAnswer() {
    assertEquals(SavedAccount.NONE, AccountFile.read(path("device-1")));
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

  @Test
  void aFileThatIsNotTextMeansSignedOut() throws IOException {
    Files.createDirectories(path("device-1").getParent());
    Files.write(path("device-1"), new byte[] {(byte) 0xFF, (byte) 0xFE});

    assertEquals(SavedAccount.NONE, AccountFile.read(path("device-1")));
  }

  @Test
  void signingOutRemovesTheTokenAndHandleFromTheFile() throws IOException {
    AccountFile.save(path("device-1"), SIGNED_IN);

    assertTrue(new AccountState(Optional.of(path("device-1")), SIGNED_IN).signOut());

    final String text = Files.readString(path("device-1"));
    assertFalse(text.contains("token"));
    assertFalse(text.contains("handle"));
    assertFalse(text.contains("t0k3n_~.-"));
  }

  @Test
  void installationsAreSignedInAndOutSeparately() {
    final var one = new AccountState(Optional.of(path("device-1")), SavedAccount.NONE);
    final var two = new AccountState(Optional.of(path("device-2")), SavedAccount.NONE);
    one.signIn(new Credentials("token-1", "steve"));
    two.signIn(new Credentials("token-2", "steve"));

    one.signOut();

    assertEquals(Optional.empty(), AccountFile.read(path("device-1")).credentials());
    assertEquals(
        Optional.of(new Credentials("token-2", "steve")),
        AccountFile.read(path("device-2")).credentials());
  }

  @Test
  void aSignInThatCannotBeSavedLastsUntilTheGameCloses() throws IOException {
    Files.createFile(home.resolve(".mcbi"));
    final var unwritable = new AccountState(Optional.of(path("device-1")), SavedAccount.NONE);
    final var withoutId = new AccountState(Optional.empty(), SavedAccount.NONE);

    assertFalse(unwritable.signIn(new Credentials("token-1", "steve")));
    assertFalse(withoutId.signIn(new Credentials("token-1", "steve")));

    assertTrue(unwritable.isSignedIn());
    assertTrue(withoutId.isSignedIn());
  }

  @Test
  void onlyTheOwnerCanOpenTheFileAndItsFolders() throws IOException {
    assumeUnixPermissions();

    AccountFile.save(path("device-1"), SIGNED_IN);

    assertEquals("rwx------", permissions(home.resolve(".mcbi")));
    assertEquals("rwx------", permissions(home.resolve(".mcbi/accounts")));
    assertEquals("rw-------", permissions(path("device-1")));
  }

  @Test
  void whatWasThereBeforeIsClosedToOthersAndOtherFilesAreKept() throws IOException {
    assumeUnixPermissions();
    final Path accounts = Files.createDirectories(home.resolve(".mcbi/accounts"));
    Files.setPosixFilePermissions(
        home.resolve(".mcbi"), PosixFilePermissions.fromString("rwxr-xr-x"));
    Files.setPosixFilePermissions(accounts, PosixFilePermissions.fromString("rwxr-xr-x"));
    final Path other = Files.writeString(home.resolve(".mcbi/other"), "kept");
    Files.setPosixFilePermissions(other, PosixFilePermissions.fromString("rw-r--r--"));
    final Path leftOver = Files.writeString(accounts.resolve("device-1.json.tmp"), "half a fi");
    Files.setPosixFilePermissions(leftOver, PosixFilePermissions.fromString("rw-r--r--"));

    AccountFile.save(path("device-1"), SIGNED_IN);

    assertEquals("rwx------", permissions(home.resolve(".mcbi")));
    assertEquals("rwx------", permissions(accounts));
    assertEquals("rw-------", permissions(path("device-1")));
    assertFalse(Files.exists(leftOver));
    assertEquals("kept", Files.readString(other));
    assertEquals("rw-r--r--", permissions(other));
  }

  // Moving the temporary file onto a folder that holds something fails, which leaves it behind.
  @Test
  void onlyTheOwnerCanOpenTheTemporaryFile() throws IOException {
    assumeUnixPermissions();
    Files.createDirectories(path("device-1").resolve("something"));

    assertFalse(AccountFile.save(path("device-1"), SIGNED_IN));

    assertEquals("rw-------", permissions(path("device-1").resolveSibling("device-1.json.tmp")));
  }

  private SavedAccount read(String text) throws IOException {
    Files.createDirectories(path("device-1").getParent());
    Files.writeString(path("device-1"), text);
    return AccountFile.read(path("device-1"));
  }

  private Path path(String deviceId) {
    return AccountFile.path(home, deviceId);
  }

  private static void assumeUnixPermissions() {
    assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));
  }

  private static String permissions(Path path) throws IOException {
    return PosixFilePermissions.toString(Files.getPosixFilePermissions(path));
  }
}
