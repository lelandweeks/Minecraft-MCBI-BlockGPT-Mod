package ai.mcbi.measurement;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

// Guesses what any of the others does.
record EitherGuesser(String name, List<Guesser> guessers) implements Guesser {
  @Override
  public Set<String> kinds() {
    final Set<String> kinds = new HashSet<>();
    guessers.forEach(guesser -> kinds.addAll(guesser.kinds()));
    return kinds;
  }

  @Override
  public Set<String> guess(ChunkSample chunk) {
    final Set<String> guessed = new HashSet<>();
    guessers.forEach(guesser -> guessed.addAll(guesser.guess(chunk)));
    return guessed;
  }

  @Override
  public Set<String> seen(String kind, ChunkSample chunk) {
    final Set<String> seen = new HashSet<>();
    guessers.stream()
        .filter(guesser -> guesser.guess(chunk).contains(kind))
        .forEach(guesser -> seen.addAll(guesser.seen(kind, chunk)));
    return seen;
  }
}
