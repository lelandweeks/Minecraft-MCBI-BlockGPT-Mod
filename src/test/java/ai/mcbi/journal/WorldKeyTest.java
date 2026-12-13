package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

class WorldKeyTest {
  @Test
  void serverIsKeyedByAddressIgnoringCase() {
    assertEquals(WorldKey.forServer("play.example.com"), WorldKey.forServer(" Play.Example.COM "));
  }

  @Test
  void portIsEncodedSoTheNameIsValidOnWindows() {
    assertEquals(
        "server_play.example.com%3A25566",
        WorldKey.forServer("play.example.com:25566").folderName());
  }

  @Test
  void realmIsKeyedByName() {
    assertEquals("realm_Our%20Realm", WorldKey.forRealm("Our Realm").folderName());
  }

  @Test
  void nonAsciiNamesStayDistinct() {
    assertNotEquals(WorldKey.forRealm("世界"), WorldKey.forRealm("世世"));
  }

  @Test
  void encodedCharactersCannotCollideWithLiteralOnes() {
    assertNotEquals(WorldKey.forRealm("a b"), WorldKey.forRealm("a%20b"));
  }

  @Test
  void serverAndRealmOfTheSameNameStayDistinct() {
    assertNotEquals(WorldKey.forServer("example"), WorldKey.forRealm("example"));
  }
}
