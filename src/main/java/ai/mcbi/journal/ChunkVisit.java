package ai.mcbi.journal;

import java.time.Instant;
import java.util.List;

// x and z are chunk coordinates, not block coordinates.
public record ChunkVisit(Instant time, String dimension, int x, int z, List<String> biomes)
    implements JournalEvent {
  public ChunkVisit {
    biomes = List.copyOf(biomes);
  }
}
