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
  void realmIsKeyedById() {
    assertEquals("realm_8123456", WorldKey.forRealm(8123456).folderName());
  }

  @Test
  void nonAsciiNamesStayDistinct() {
    assertNotEquals(WorldKey.forServer("世界"), WorldKey.forServer("世世"));
  }

  @Test
  void encodedCharactersCannotCollideWithLiteralOnes() {
    assertNotEquals(WorldKey.forServer("a b"), WorldKey.forServer("a%20b"));
  }

  @Test
  void aServerNamedLikeARealmsIdStaysDistinct() {
    assertNotEquals(WorldKey.forServer("8123456"), WorldKey.forRealm(8123456));
  }
}
