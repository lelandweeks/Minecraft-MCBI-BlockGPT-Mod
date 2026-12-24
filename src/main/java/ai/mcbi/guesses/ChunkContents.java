package ai.mcbi.guesses;

import java.util.Map;
import java.util.Set;

// Full ids, such as minecraft:rail. blocks holds how many of each block the chunk has.
public record ChunkContents(String dimension, Set<String> biomes, Map<String, Integer> blocks) {
  public ChunkContents {
    biomes = Set.copyOf(biomes);
    blocks = Map.copyOf(blocks);
  }
}
