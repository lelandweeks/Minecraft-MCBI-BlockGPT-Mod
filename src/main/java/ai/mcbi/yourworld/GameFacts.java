package ai.mcbi.yourworld;

import ai.mcbi.journal.Place;
import java.util.Optional;
import java.util.Set;

// What the game tells about the open world. spawn is empty when a server never sent it. biomes are
// the ids this game version has.
public record GameFacts(Optional<Place> spawn, Set<String> biomes) {
  public GameFacts {
    biomes = Set.copyOf(biomes);
  }
}
