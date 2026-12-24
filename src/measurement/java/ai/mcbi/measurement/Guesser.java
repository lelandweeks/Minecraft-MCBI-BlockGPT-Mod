package ai.mcbi.measurement;

import java.util.Set;

// One line of the report for each of kinds. seen gives the blocks or pieces behind a guess.
interface Guesser {
  String name();

  Set<String> kinds();

  Set<String> guess(ChunkSample chunk);

  Set<String> seen(String kind, ChunkSample chunk);
}
