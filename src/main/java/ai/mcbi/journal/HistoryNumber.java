package ai.mcbi.journal;

import java.util.Collection;
import java.util.Optional;
import java.util.function.IntFunction;

// Tells the histories of one server or Realm apart. The player starts another when its map is new.
public final class HistoryNumber {
  public static final int FIRST = 1;

  // A # as WorldKey writes it in a folder name.
  private static final String ENCODED_MARK = "%23";

  private HistoryNumber() {}

  // folderNames are those in the game folder's journal folder.
  public static int findCurrent(Collection<String> folderNames, IntFunction<WorldKey> keyOfNumber) {
    return folderNames.stream()
        .flatMap(name ->
            read(name)
                .filter(number -> keyOfNumber.apply(number).folderName().equals(name))
                .stream())
        .reduce(FIRST, Math::max);
  }

  // The first history has the id a server or Realm had before it could have several.
  static String addToId(String worldId, int number) {
    return number == FIRST ? worldId : worldId + "#" + number;
  }

  public static String addToName(String worldName, int number) {
    return number == FIRST ? worldName : worldName + " (" + number + ")";
  }

  private static Optional<Integer> read(String folderName) {
    final int mark = folderName.lastIndexOf(ENCODED_MARK);
    if (mark < 0) {
      return Optional.empty();
    }
    try {
      return Optional.of(Integer.parseInt(folderName.substring(mark + ENCODED_MARK.length())));
    } catch (NumberFormatException exception) {
      return Optional.empty();
    }
  }
}
