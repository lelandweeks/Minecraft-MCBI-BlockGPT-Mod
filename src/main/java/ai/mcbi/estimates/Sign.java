package ai.mcbi.estimates;

import java.util.List;
import java.util.Map;

// Shows when the chunk holds at least this many of the blocks, all of them counted together. Only
// whole sections from minY up to and not including maxY count, so both are multiples of 16. The
// rules file leaves them out where any height counts.
record Sign(List<String> blocks, int atLeast, Integer minY, Integer maxY) {
  Sign {
    blocks = List.copyOf(blocks);
    minY = minY == null ? Integer.MIN_VALUE : minY;
    maxY = maxY == null ? Integer.MAX_VALUE : maxY;
  }

  boolean isIn(ChunkContents chunk) {
    int count = 0;
    for (String block : blocks) {
      for (Map.Entry<Integer, Integer> section :
          chunk.blocks().getOrDefault(block, Map.of()).entrySet()) {
        if (section.getKey() >= minY && section.getKey() < maxY) {
          count += section.getValue();
        }
      }
    }
    return count >= atLeast;
  }
}
