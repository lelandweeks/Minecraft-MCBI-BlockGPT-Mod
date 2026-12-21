package ai.mcbi.sync;

import java.time.Duration;
import java.util.Optional;

// The answer to POST /api/mod/worlds/sync.
public sealed interface SendAnswer {
  // confirmedEvent is how many events from this computer the site holds, whether it took the
  // request or refused it as out of order.
  record Counted(int confirmedEvent, boolean isAccepted) implements SendAnswer {}

  record TooLarge() implements SendAnswer {}

  record RateLimited(Optional<Duration> retryAfter) implements SendAnswer {}

  // An answer the mod has no use for. The same request would most likely get it again.
  record Refused() implements SendAnswer {}

  // No answer came.
  record Failed() implements SendAnswer {}
}
