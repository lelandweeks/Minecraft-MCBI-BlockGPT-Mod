package ai.mcbi.estimates;

import java.util.List;
import java.util.Set;

// key is the structure's group key in structures.json. No biomes means any biome. Each entry of
// anyOf is a list of signs that must all be in the chunk, and one such list is enough.
record EstimateRule(
    String key, Set<String> dimensionTypes, Set<String> biomes, List<List<Sign>> anyOf) {
  boolean pointsTo(ChunkContents chunk) {
    return dimensionTypes.contains(chunk.dimensionType())
        && isInBiome(chunk)
        && anyOf.stream()
            .anyMatch(together -> together.stream().allMatch(sign -> sign.isIn(chunk)));
  }

  private boolean isInBiome(ChunkContents chunk) {
    return biomes.isEmpty() || chunk.biomes().stream().anyMatch(biomes::contains);
  }
}
