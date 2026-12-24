package ai.mcbi.guesses;

import java.util.List;
import java.util.Set;

// key is the structure's group key in structures.json. No biomes means any biome. Each entry of
// strict and wide is a list of signs that must all be in the chunk, and one such list is enough.
record GuessRule(
    String key,
    Set<String> dimensions,
    Set<String> biomes,
    List<List<Sign>> strict,
    List<List<Sign>> wide) {

  boolean pointsTo(ChunkContents chunk, RuleSet ruleSet) {
    if (!dimensions.contains(chunk.dimension()) || !isInBiome(chunk)) {
      return false;
    }
    return signs(ruleSet).stream()
        .anyMatch(together -> together.stream().allMatch(sign -> sign.isIn(chunk)));
  }

  List<List<Sign>> signs(RuleSet ruleSet) {
    return switch (ruleSet) {
      case STRICT -> strict;
      case WIDE -> wide;
    };
  }

  private boolean isInBiome(ChunkContents chunk) {
    return biomes.isEmpty() || chunk.biomes().stream().anyMatch(biomes::contains);
  }
}
