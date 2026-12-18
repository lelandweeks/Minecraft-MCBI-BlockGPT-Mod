package ai.mcbi.account;

import java.time.Duration;
import java.util.Optional;

// The answer to one POST /api/mod/token.
public sealed interface TokenAnswer {
  record Approved(Credentials credentials) implements TokenAnswer {}

  record Pending() implements TokenAnswer {}

  record SlowDown() implements TokenAnswer {}

  // retryAfter is empty when mcbi.ai did not say how long to wait.
  record RateLimited(Optional<Duration> retryAfter) implements TokenAnswer {}

  record Failed(AccountFailure failure) implements TokenAnswer {}
}
