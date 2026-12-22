package ai.mcbi.answers;

import ai.mcbi.journal.ChunkPosition;
import java.util.Set;

// x and z are block coordinates: the center of the busiest chunk, the one with the most time.
public record FavoritePlace(
    ChunkPosition busiestChunk,
    int x,
    int z,
    long seconds,
    int containerCount,
    Set<ChunkPosition> chunks) {
  public FavoritePlace {
    chunks = Set.copyOf(chunks);
  }

  public String dimension() {
    return busiestChunk.dimension();
  }
}
