package ai.mcbi.measurement;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

// Guesses each structure in its own way.
record RecommendedGuesser(Map<String, Guesser> ways) implements Guesser {
  static RecommendedGuesser of(Guesser chosen, Guesser pieces, Guesser either, Guesser withFences) {
    return new RecommendedGuesser(
        Map.ofEntries(
            Map.entry("abandoned-camp", pieces),
            Map.entry("ancient-city", either),
            Map.entry("bastion-remnant", pieces),
            Map.entry("desert-temple", pieces),
            Map.entry("end-city", either),
            Map.entry("igloo", pieces),
            Map.entry("jungle-temple", pieces),
            Map.entry("mineshaft", pieces),
            Map.entry("nether-fortress", withFences),
            Map.entry("ocean-monument", pieces),
            Map.entry("ocean-ruins", chosen),
            Map.entry("pillager-outpost", pieces),
            Map.entry("ruined-portal", chosen),
            Map.entry("shipwreck", pieces),
            Map.entry("stronghold", either),
            Map.entry("trail-ruins", pieces),
            Map.entry("trial-chamber", pieces),
            Map.entry("village", pieces),
            Map.entry("witch-hut", chosen),
            Map.entry("woodland-mansion", pieces)));
  }

  @Override
  public String name() {
    return "recommended";
  }

  @Override
  public Set<String> kinds() {
    return ways.keySet();
  }

  @Override
  public Set<String> guess(ChunkSample chunk) {
    final Set<String> guessed = new HashSet<>();
    ways.forEach((kind, way) -> {
      if (way.guess(chunk).contains(kind)) {
        guessed.add(kind);
      }
    });
    return guessed;
  }

  @Override
  public Set<String> seen(String kind, ChunkSample chunk) {
    return ways.get(kind).seen(kind, chunk);
  }
}
