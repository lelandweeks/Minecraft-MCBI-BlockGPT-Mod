package ai.mcbi.guesses;

import java.util.List;
import java.util.Set;

// No biomes means any biome. Each entry of anyOf is a list of signs that must all be in the chunk,
// and one such list is enough.
record Signs(Set<String> biomes, List<List<Sign>> anyOf) {
  boolean areIn(ChunkContents chunk) {
    return isInBiome(chunk)
        && anyOf.stream()
            .anyMatch(together -> together.stream().allMatch(sign -> sign.isIn(chunk)));
  }

  private boolean isInBiome(ChunkContents chunk) {
    return biomes.isEmpty() || chunk.biomes().stream().anyMatch(biomes::contains);
  }
}
