package ai.mcbi.account;

import java.time.Duration;
import java.util.Optional;

// The answer to one POST /api/mod/unlink.
public sealed interface UnlinkAnswer {
  // mcbi.ai deleted the token, or no longer accepts it because it was already unlinked there.
  record Unlinked() implements UnlinkAnswer {}

  // A rate limit, or no answer. retryAfter is empty when mcbi.ai did not say how long to wait.
  record TryAgain(Optional<Duration> retryAfter) implements UnlinkAnswer {}

  record Refused() implements UnlinkAnswer {}
}
