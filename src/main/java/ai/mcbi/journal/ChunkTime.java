package ai.mcbi.journal;

import java.time.Instant;
import java.util.List;

// chunkSeconds holds the seconds spent in each chunk since the previous chunk_time event, not
// totals.
public record ChunkTime(Instant time, List<ChunkSeconds> chunkSeconds) implements JournalEvent {
  public ChunkTime {
    chunkSeconds = List.copyOf(chunkSeconds);
  }
}
