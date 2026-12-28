package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.IntFunction;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class HistoryNumberTest {
  private static final String SERVER = "Play.Example.com:25566";
  private static final String FIRST_FOLDER = "server_play.example.com%3A25566";
  private static final long REALM = 8123456;

  @Test
  void eachHistoryOfAServerHasItsOwnIdAndFolder() {
    assertEquals(
        List.of("play.example.com:25566", "play.example.com:25566#2", "play.example.com:25566#3"),
        ids(number -> new WorldSource.Server(SERVER, number)));
    assertEquals(
        List.of(FIRST_FOLDER, FIRST_FOLDER + "%232", FIRST_FOLDER + "%233"),
        folders(number -> WorldKey.forServer(SERVER, number)));
  }

  @Test
  void eachHistoryOfARealmHasItsOwnIdAndFolder() {
    assertEquals(
        List.of("8123456", "8123456#2", "8123456#3"),
        ids(number -> new WorldSource.Realm(REALM, number)));
    assertEquals(
        List.of("realm_8123456", "realm_8123456%232", "realm_8123456%233"),
        folders(number -> WorldKey.forRealm(REALM, number)));
  }

  @Test
  void theHighestNumberWithAFolderIsInUse() {
    assertEquals(1, currentOfServer());
    assertEquals(1, currentOfServer(FIRST_FOLDER));
    assertEquals(2, currentOfServer(FIRST_FOLDER, FIRST_FOLDER + "%232"));
    assertEquals(10, currentOfServer(FIRST_FOLDER + "%2310", FIRST_FOLDER + "%239", FIRST_FOLDER));
    assertEquals(
        3,
        HistoryNumber.findCurrent(
            List.of("realm_8123456", "realm_8123456%233"),
            number -> WorldKey.forRealm(REALM, number)));
  }

  @Test
  void foldersOfOtherWorldsAndOtherNamesDoNotCount() {
    assertEquals(
        1,
        currentOfServer(
            FIRST_FOLDER,
            "server_play.example.com%232",
            "server_other.example.com%3A25566%234",
            "realm_8123456%235",
            FIRST_FOLDER + "%2302",
            FIRST_FOLDER + "%23two",
            FIRST_FOLDER + "%232 copy",
            FIRST_FOLDER + "%2399999999999"));
  }

  @Test
  void theNameHasTheNumberFromTheSecondHistoryOn() {
    assertEquals("CommunityCraft", HistoryNumber.addToName("CommunityCraft", 1));
    assertEquals("CommunityCraft (2)", HistoryNumber.addToName("CommunityCraft", 2));
  }

  private static int currentOfServer(String... folderNames) {
    return HistoryNumber.findCurrent(
        List.of(folderNames), number -> WorldKey.forServer(SERVER, number));
  }

  private static List<String> ids(IntFunction<WorldSource> sourceOfNumber) {
    final var ids = new WorldIds(Path.of("unused"));
    return firstThree()
        .map(sourceOfNumber::apply)
        .map(ids::worldId)
        .map(Optional::orElseThrow)
        .toList();
  }

  private static List<String> folders(IntFunction<WorldKey> keyOfNumber) {
    return firstThree().map(keyOfNumber::apply).map(WorldKey::folderName).toList();
  }

  private static Stream<Integer> firstThree() {
    return IntStream.rangeClosed(1, 3).boxed();
  }
}
