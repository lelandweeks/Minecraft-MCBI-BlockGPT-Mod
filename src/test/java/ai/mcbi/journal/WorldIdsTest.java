package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorldIdsTest {
  @TempDir Path folder;

  private Path original;
  private Path other;

  @BeforeEach
  void makeSaves() throws IOException {
    original = Files.createDirectory(folder.resolve("original"));
    other = folder.resolve("other");
  }

  @Test
  void theDeviceIdIsMadeOnceAndKept() {
    final String deviceId = computer("one").deviceId().orElseThrow();

    assertEquals(Optional.of(deviceId), computer("one").deviceId());
    assertNotEquals(Optional.of(deviceId), computer("two").deviceId());
  }

  @Test
  void aWorldKeepsItsIdBetweenGames() {
    final String id = open("one", original);

    assertEquals(id, open("one", original));
  }

  @Test
  void aCopyOnTheSameComputerGetsItsOwnId() throws IOException {
    final String id = open("one", original);
    copySave(original, other);

    final String copyId = open("one", other);

    assertNotEquals(id, copyId);
    assertEquals(copyId, open("one", other));
    assertEquals(id, open("one", original));
  }

  @Test
  void aCopyOnAnotherComputerIsTheSameWorld() throws IOException {
    final String id = open("one", original);
    copySave(original, other);

    assertEquals(id, open("two", other));
  }

  @Test
  void aRenamedSaveFolderKeepsItsId() throws IOException {
    final String id = open("one", original);
    Files.move(original, other);

    assertEquals(id, open("one", other));
  }

  @Test
  void aSaveReachedByAnotherPathIsNotACopy() throws IOException {
    final String id = open("one", original);
    Files.createSymbolicLink(other, original);

    assertEquals(id, open("one", other));
  }

  @Test
  void aMovedWorldKeepsItsIdWhenAnotherWorldTookItsOldFolder() throws IOException {
    final String id = open("one", original);
    Files.move(original, other);
    Files.createDirectory(original);
    final String newId = open("one", original);

    assertNotEquals(id, newId);
    assertEquals(id, open("one", other));
  }

  @Test
  void aBackupRestoredToItsFolderIsTheSameWorld() throws IOException {
    final String id = open("one", original);
    copySave(original, other);
    Files.delete(original.resolve(WorldIds.WORLD_FILE));
    copySave(other, original);

    assertEquals(id, open("one", original));
  }

  @Test
  void aCopiedGameFolderGetsItsOwnIdAndTheOriginalKeepsIts() throws IOException {
    final Optional<String> id = computer("one").deviceId();
    copyComputer("one", "copy");

    final Optional<String> copyId = computer("copy").deviceId();

    assertNotEquals(id, copyId);
    assertEquals(copyId, computer("copy").deviceId());
    assertEquals(id, computer("one").deviceId());
  }

  @Test
  void aMovedGameFolderKeepsItsIdAndACopyOfItGetsItsOwn() throws IOException {
    final Optional<String> id = computer("one").deviceId();
    Files.move(folder.resolve("one"), folder.resolve("renamed"));

    assertEquals(id, computer("renamed").deviceId());

    copyComputer("renamed", "one");
    assertNotEquals(id, computer("one").deviceId());
  }

  @Test
  void aMovedGameFolderKeepsItsIdWhenAnotherOneTookItsPlace() throws IOException {
    final Optional<String> id = computer("one").deviceId();
    Files.move(folder.resolve("one"), folder.resolve("renamed"));
    assertNotEquals(id, computer("one").deviceId());

    assertEquals(id, computer("renamed").deviceId());
  }

  @Test
  void aGameFolderReachedByAnotherPathIsNotACopy() throws IOException {
    final Optional<String> id = computer("one").deviceId();
    Files.createSymbolicLink(folder.resolve("link"), folder.resolve("one"));

    assertEquals(id, computer("link").deviceId());
  }

  @Test
  void aFileWithoutAGameFolderKeepsItsIdAndGetsTheCurrentFolder() throws IOException {
    final String id = "0b4c6f0e-6f5b-4c1e-9d55-2f1f0a7c9e31";
    final Path file = folder.resolve("one").resolve(WorldIds.COMPUTER_FILE);
    Files.createDirectories(file.getParent());
    Files.writeString(file, "{\"schema_version\":1,\"device_id\":\"" + id + "\",\"worlds\":[]}");

    assertEquals(Optional.of(id), computer("one").deviceId());

    copyComputer("one", "copy");
    assertNotEquals(Optional.of(id), computer("copy").deviceId());
  }

  @Test
  void aWorldCopiedWithItsGameFolderGetsItsOwnId() throws IOException {
    final String id = open("one", original);
    copyComputer("one", "copy");
    copySave(original, other);

    final String copyId = open("copy", other);

    assertNotEquals(id, copyId);
    assertEquals(copyId, open("copy", other));
    assertEquals(id, open("one", original));
  }

  @Test
  void serversAndRealmsAreKnownByAddressAndId() {
    final WorldIds ids = computer("one");

    assertEquals(
        Optional.of("play.example.com:25566"),
        ids.worldId(new WorldSource.Server(" Play.Example.com:25566", HistoryNumber.FIRST)));
    assertEquals(
        Optional.of("8123456"), ids.worldId(new WorldSource.Realm(8123456, HistoryNumber.FIRST)));
  }

  private WorldIds computer(String name) {
    return new WorldIds(folder.resolve(name));
  }

  // A new WorldIds each time, as after a restart of the game.
  private String open(String computer, Path save) {
    return computer(computer).worldId(new WorldSource.Save(save, 1)).orElseThrow();
  }

  private void copyComputer(String from, String to) throws IOException {
    final Path copied = folder.resolve(to).resolve(WorldIds.COMPUTER_FILE);
    Files.createDirectories(copied.getParent());
    Files.copy(folder.resolve(from).resolve(WorldIds.COMPUTER_FILE), copied);
  }

  private static void copySave(Path from, Path to) throws IOException {
    final Path copied = to.resolve(WorldIds.WORLD_FILE);
    Files.createDirectories(copied.getParent());
    Files.copy(from.resolve(WorldIds.WORLD_FILE), copied, StandardCopyOption.REPLACE_EXISTING);
  }
}
