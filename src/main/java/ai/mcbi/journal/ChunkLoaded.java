package ai.mcbi.journal;

import java.time.Instant;
import java.util.List;

// x and z are chunk coordinates, not block coordinates. time is when the client first loaded it.
public record ChunkLoaded(Instant time, String dimension, int x, int z, List<String> biomes)
    implements JournalEvent {
  public ChunkLoaded {
    biomes = List.copyOf(biomes);
  }
}
