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
  void serversAndRealmsAreKnownByAddressAndId() {
    final WorldIds ids = computer("one");

    assertEquals(
        Optional.of("play.example.com:25566"),
        ids.worldId(new WorldSource.Server(" Play.Example.com:25566", HistoryNumber.FIRST)));
    assertEquals(
        Optional.of("8123456"), ids.worldId(new WorldSource.Realm(8123456, HistoryNumber.FIRST)));
  }

  private WorldIds computer(String name) {
    return new WorldIds(folder.resolve(name).resolve(WorldIds.COMPUTER_FILE));
  }

  // A new WorldIds each time, as after a restart of the game.
  private String open(String computer, Path save) {
    return computer(computer).worldId(new WorldSource.Save(save, 1)).orElseThrow();
  }

  private static void copySave(Path from, Path to) throws IOException {
    final Path copied = to.resolve(WorldIds.WORLD_FILE);
    Files.createDirectories(copied.getParent());
    Files.copy(from.resolve(WorldIds.WORLD_FILE), copied, StandardCopyOption.REPLACE_EXISTING);
  }
}
