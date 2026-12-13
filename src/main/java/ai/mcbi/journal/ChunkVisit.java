package ai.mcbi.journal;

import java.util.List;

// x and z are chunk coordinates, not block coordinates.
public record ChunkVisit(String dimension, int x, int z, List<String> biomes) {
  public ChunkVisit {
    biomes = List.copyOf(biomes);
  }
}
