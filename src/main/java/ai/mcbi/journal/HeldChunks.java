package ai.mcbi.journal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

// The chunks the client may hold around the player, for recording those that loaded while the
// journal was off: they do not load again when it is turned on.
public final class HeldChunks {
  // The game's ClientChunkCache holds chunks within max(2, view distance) + 3 of the view center.
  private static final int MIN_VIEW_DISTANCE = 2;
  private static final int CACHE_MARGIN = 3;

  private HeldChunks() {}

  // Nearest first, so the chunks around the player are looked up first.
  public static List<ChunkPosition> around(ChunkPosition center, int viewDistance) {
    final int radius = Math.max(MIN_VIEW_DISTANCE, viewDistance) + CACHE_MARGIN;
    final List<ChunkPosition> chunks = new ArrayList<>();
    for (int x = center.x() - radius; x <= center.x() + radius; x++) {
      for (int z = center.z() - radius; z <= center.z() + radius; z++) {
        chunks.add(new ChunkPosition(center.dimension(), x, z));
      }
    }
    chunks.sort(Comparator.comparingInt(chunk -> squaredDistance(chunk, center)));
    return chunks;
  }

  private static int squaredDistance(ChunkPosition chunk, ChunkPosition center) {
    final int xGap = chunk.x() - center.x();
    final int zGap = chunk.z() - center.z();
    return xGap * xGap + zGap * zGap;
  }
}
