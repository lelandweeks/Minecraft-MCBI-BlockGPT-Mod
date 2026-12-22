package ai.mcbi.sync;

import ai.mcbi.journal.DeviceEvent;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

// The answer to GET /api/mod/worlds/<world_key>/memory.
public sealed interface MemoryAnswer {
  // An empty page is the end.
  record Page(List<DeviceEvent> events, String cursor) implements MemoryAnswer {
    public Page {
      events = List.copyOf(events);
    }
  }

  record UnknownWorld() implements MemoryAnswer {}

  record RateLimited(Optional<Duration> retryAfter) implements MemoryAnswer {}

  record Failed() implements MemoryAnswer {}
}
