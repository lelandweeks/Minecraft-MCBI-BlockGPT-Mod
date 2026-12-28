package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

class WorldKeyTest {
  @Test
  void serverIsKeyedByAddressIgnoringCase() {
    assertEquals(
        WorldKey.forServer("play.example.com", HistoryNumber.FIRST),
        WorldKey.forServer(" Play.Example.COM ", HistoryNumber.FIRST));
  }

  @Test
  void portIsEncodedSoTheNameIsValidOnWindows() {
    assertEquals(
        "server_play.example.com%3A25566",
        WorldKey.forServer("play.example.com:25566", HistoryNumber.FIRST).folderName());
  }

  @Test
  void realmIsKeyedById() {
    assertEquals("realm_8123456", WorldKey.forRealm(8123456, HistoryNumber.FIRST).folderName());
  }

  @Test
  void nonAsciiNamesStayDistinct() {
    assertNotEquals(
        WorldKey.forServer("世界", HistoryNumber.FIRST),
        WorldKey.forServer("世世", HistoryNumber.FIRST));
  }

  @Test
  void encodedCharactersCannotCollideWithLiteralOnes() {
    assertNotEquals(
        WorldKey.forServer("a b", HistoryNumber.FIRST),
        WorldKey.forServer("a%20b", HistoryNumber.FIRST));
  }

  @Test
  void aServerNamedLikeARealmsIdStaysDistinct() {
    assertNotEquals(
        WorldKey.forServer("8123456", HistoryNumber.FIRST),
        WorldKey.forRealm(8123456, HistoryNumber.FIRST));
  }
}
