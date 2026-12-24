package ai.mcbi.guesses;

import java.util.Set;

// key is the structure's group key in structures.json.
record GuessRule(String key, Set<String> dimensions, Signs strict, Signs wide, Signs chosen) {
  boolean pointsTo(ChunkContents chunk, RuleSet ruleSet) {
    return dimensions.contains(chunk.dimension()) && signs(ruleSet).areIn(chunk);
  }

  Signs signs(RuleSet ruleSet) {
    return switch (ruleSet) {
      case STRICT -> strict;
      case WIDE -> wide;
      case CHOSEN -> chosen;
    };
  }
}
