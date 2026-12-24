package ai.mcbi.guesses;

import java.util.List;

// Shows when the chunk holds at least this many of the blocks, all of them counted together.
record Sign(List<String> blocks, int atLeast) {
  Sign {
    blocks = List.copyOf(blocks);
  }

  boolean isIn(ChunkContents chunk) {
    int count = 0;
    for (String block : blocks) {
      count += chunk.blocks().getOrDefault(block, 0);
    }
    return count >= atLeast;
  }
}
