package ai.mcbi.measurement;

import ai.mcbi.guesses.ChunkContents;
import java.util.Set;

// One line of the report for each of kinds. seen gives the blocks behind a guess.
interface Guesser {
  String name();

  Set<String> kinds();

  Set<String> guess(ChunkContents chunk);

  Set<String> seen(String kind, ChunkContents chunk);
}
