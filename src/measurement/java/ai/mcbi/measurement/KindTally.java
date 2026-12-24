package ai.mcbi.measurement;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

// The counts for one kind of structure and one guesser.
final class KindTally {
  // Chosen: the rest are rare and make the table unreadable.
  private static final int CAUSES_SHOWN = 8;

  private int otherChunks;
  private int wrong;
  private int ownChunks;
  private int right;
  private final Map<String, Boolean> structuresFound = new HashMap<>();
  private final Map<String, Integer> othersInWrong = new HashMap<>();
  private final Map<String, Integer> blocksInWrong = new HashMap<>();

  void addChunk(boolean isHeld, boolean isGuessed) {
    if (isHeld) {
      ownChunks++;
      right += isGuessed ? 1 : 0;
    } else {
      otherChunks++;
      wrong += isGuessed ? 1 : 0;
    }
  }

  // others are the structures in the chunk, and blocks those in it that the rules count.
  void addWrongGuess(Set<String> others, Set<String> blocks) {
    others.forEach(other -> othersInWrong.merge(other, 1, Integer::sum));
    blocks.forEach(id -> blocksInWrong.merge(id.substring(id.indexOf(':') + 1), 1, Integer::sum));
  }

  void addStructureChunk(String structure, boolean isGuessed) {
    structuresFound.merge(structure, isGuessed, Boolean::logicalOr);
  }

  String toRow() {
    final int found = (int) structuresFound.values().stream().filter(isFound -> isFound).count();
    return String.join(
        " | ",
        "%d of %d".formatted(wrong, otherChunks),
        share(right, right + wrong),
        share(right, ownChunks),
        share(found, structuresFound.size()),
        mostCommon(othersInWrong),
        mostCommon(blocksInWrong));
  }

  // Each with the number of wrong guesses it was there for.
  private static String mostCommon(Map<String, Integer> causes) {
    return causes.entrySet().stream()
        .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
        .limit(CAUSES_SHOWN)
        .map(cause -> cause.getKey() + " " + cause.getValue())
        .collect(Collectors.joining(", "));
  }

  private static String share(int part, int whole) {
    return whole == 0 ? "none" : "%.1f%% (%d of %d)".formatted(100.0 * part / whole, part, whole);
  }
}
