package ai.mcbi.answers;

// Converts one coordinate, x or z, between chunks and blocks.
public final class ChunkCenter {
  // Set by the game.
  private static final int CHUNK_SIZE = 16;

  private ChunkCenter() {}

  // The block at the middle of the chunk.
  public static int block(int chunk) {
    return chunk * CHUNK_SIZE + CHUNK_SIZE / 2;
  }

  public static int chunkOf(int block) {
    return Math.floorDiv(block, CHUNK_SIZE);
  }
}
