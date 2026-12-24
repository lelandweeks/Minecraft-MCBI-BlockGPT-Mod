package ai.mcbi.measurement;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// The counts for one kind of structure under one rule set.
final class KindTally {
  private int randomOtherChunks;
  private int otherChunks;
  private int randomWrong;
  private int wrong;
  private int randomRight;
  private int ownChunks;
  private int ownChunksFound;
  private final Map<String, Boolean> structuresFound = new HashMap<>();
  private final Map<String, Integer> causes = new HashMap<>();

  void addOwnChunk(boolean isRandom, boolean isGuessed) {
    ownChunks++;
    if (isGuessed) {
      ownChunksFound++;
      randomRight += isRandom ? 1 : 0;
    }
  }

  void addOtherChunk(boolean isRandom) {
    otherChunks++;
    randomOtherChunks += isRandom ? 1 : 0;
  }

  void addWrongGuess(boolean isRandom, String cause) {
    wrong++;
    randomWrong += isRandom ? 1 : 0;
    causes.merge(cause, 1, Integer::sum);
  }

  void addStructureChunk(String structure, boolean isGuessed) {
    structuresFound.merge(structure, isGuessed, Boolean::logicalOr);
  }

  String toRow() {
    final int found = (int) structuresFound.values().stream().filter(isFound -> isFound).count();
    return String.join(
        " | ",
        "%d of %d".formatted(wrong, otherChunks),
        "%d of %d".formatted(randomWrong, randomOtherChunks),
        share(randomRight, randomRight + randomWrong),
        share(ownChunksFound, ownChunks),
        share(found, structuresFound.size()),
        causes());
  }

  private String causes() {
    final List<Map.Entry<String, Integer>> sorted =
        causes.entrySet().stream()
            .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
            .toList();
    return sorted.stream()
        .map(cause -> cause.getKey() + ": " + cause.getValue())
        .collect(Collectors.joining("; "));
  }

  private static String share(int part, int whole) {
    return whole == 0 ? "none" : "%.1f%% (%d of %d)".formatted(100.0 * part / whole, part, whole);
  }
}
