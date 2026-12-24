package ai.mcbi.guesses;

import java.util.Map;
import java.util.Set;

// Full ids, such as minecraft:rail. blocks holds how many of each block are in each section, a
// layer 16 blocks high, by the height of the section's lowest block.
public record ChunkContents(
    String dimension, Set<String> biomes, Map<String, Map<Integer, Integer>> blocks) {
  public ChunkContents {
    biomes = Set.copyOf(biomes);
    blocks = Map.copyOf(blocks);
  }
}
