package ai.mcbi.journal;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Time the player spends in each chunk, handed out as whole seconds at most once a minute. Times
// are System.nanoTime values. Not thread-safe.
public final class ChunkTimer {
  // Chosen: one chunk_time line a minute keeps the log small, and a crash loses about a minute.
  private static final Duration WRITE_INTERVAL = Duration.ofMinutes(1);

  // Chosen: the client ticks every 50 ms, so a longer gap than this means the game froze or the
  // computer slept, and that time counts nowhere.
  private static final Duration MAX_TICK_GAP = Duration.ofSeconds(5);

  private static final long NANOS_PER_SECOND = Duration.ofSeconds(1).toNanos();

  private final Map<ChunkPosition, Long> nanosByChunk = new LinkedHashMap<>();
  private long lastTickNanos;
  private long lastWriteNanos;

  public void start(long nowNanos) {
    nanosByChunk.clear();
    lastTickNanos = nowNanos;
    lastWriteNanos = nowNanos;
  }

  // Empty until a minute has passed since the last write and some chunk holds a whole second.
  public Optional<List<ChunkSeconds>> count(ChunkPosition chunk, long nowNanos) {
    final long gap = nowNanos - lastTickNanos;
    if (gap <= MAX_TICK_GAP.toNanos()) {
      nanosByChunk.merge(chunk, gap, Long::sum);
    }
    return tick(nowNanos);
  }

  // The time since the last call counts nowhere, as while paused or loading.
  public Optional<List<ChunkSeconds>> skip(long nowNanos) {
    return tick(nowNanos);
  }

  // On leaving the world. A part of a second left in a chunk is dropped.
  public List<ChunkSeconds> stop() {
    final List<ChunkSeconds> seconds = takeWholeSeconds();
    nanosByChunk.clear();
    return seconds;
  }

  private Optional<List<ChunkSeconds>> tick(long nowNanos) {
    lastTickNanos = nowNanos;
    if (nowNanos - lastWriteNanos < WRITE_INTERVAL.toNanos()) {
      return Optional.empty();
    }
    lastWriteNanos = nowNanos;
    final List<ChunkSeconds> seconds = takeWholeSeconds();
    return seconds.isEmpty() ? Optional.empty() : Optional.of(seconds);
  }

  // The part of a second left in each chunk stays for the next take.
  private List<ChunkSeconds> takeWholeSeconds() {
    final List<ChunkSeconds> taken = new ArrayList<>();
    for (Map.Entry<ChunkPosition, Long> entry : nanosByChunk.entrySet()) {
      final long seconds = entry.getValue() / NANOS_PER_SECOND;
      if (seconds > 0) {
        taken.add(new ChunkSeconds(entry.getKey(), (int) seconds));
        entry.setValue(entry.getValue() - seconds * NANOS_PER_SECOND);
      }
    }
    return taken;
  }
}
