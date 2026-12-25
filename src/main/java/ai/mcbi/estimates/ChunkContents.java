package ai.mcbi.estimates;

import java.util.Map;
import java.util.Set;

// Full ids, such as minecraft:rail. dimensionType is not the dimension's own id, which on some
// servers
// is the world's name. blocks holds how many of each block are in each section, a
// layer 16 blocks high, by the height of the section's lowest block.
public record ChunkContents(
    String dimensionType, Set<String> biomes, Map<String, Map<Integer, Integer>> blocks) {
  public ChunkContents {
    biomes = Set.copyOf(biomes);
    blocks = Map.copyOf(blocks);
  }
}
