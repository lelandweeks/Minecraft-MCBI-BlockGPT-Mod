package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

class WorldKeyTest {
  @Test
  void singleplayerWorldIsKeyedBySaveFolder() {
    assertEquals("world_New%20World.json", WorldKey.forSingleplayer("New World").fileName());
  }

  @Test
  void serverIsKeyedByAddressIgnoringCase() {
    assertEquals(WorldKey.forServer("play.example.com"), WorldKey.forServer(" Play.Example.COM "));
  }

  @Test
  void portIsEncodedSoTheNameIsValidOnWindows() {
    assertEquals(
        "server_play.example.com%3A25566.json",
        WorldKey.forServer("play.example.com:25566").fileName());
  }

  @Test
  void nonAsciiFolderNamesStayDistinct() {
    assertNotEquals(WorldKey.forSingleplayer("世界"), WorldKey.forSingleplayer("世世"));
  }

  @Test
  void encodedCharactersCannotCollideWithLiteralOnes() {
    assertNotEquals(WorldKey.forSingleplayer("a b"), WorldKey.forSingleplayer("a%20b"));
  }

  @Test
  void worldAndServerOfTheSameNameStayDistinct() {
    assertNotEquals(WorldKey.forSingleplayer("example"), WorldKey.forServer("example"));
  }
}
