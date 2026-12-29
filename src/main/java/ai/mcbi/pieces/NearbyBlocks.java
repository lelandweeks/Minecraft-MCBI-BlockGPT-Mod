package ai.mcbi.pieces;

import java.util.function.IntPredicate;

// The blocks in and around one chunk, each as the number BlockKinds gives it.
public interface NearbyBlocks {
  // The chunk is 16 by 16 blocks from here.
  int chunkMinX();

  int chunkMinZ();

  // BlockKinds.UNKNOWN outside the chunks the game has loaded.
  int kindAt(int x, int y, int z);

  void forEach(IntPredicate isWanted, FoundBlock found);

  @FunctionalInterface
  interface FoundBlock {
    void accept(int x, int y, int z, int kind);
  }
}
