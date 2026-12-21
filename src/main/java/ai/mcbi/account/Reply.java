package ai.mcbi.account;

import java.time.Duration;
import java.util.Optional;

// What came of one request to /api/mod/.
public sealed interface Reply {
  record Answered(int status, String body, Optional<Duration> retryAfter) implements Reply {
    // A record's own toString would print the body, which can hold the token.
    @Override
    public String toString() {
      return "Answered[status=" + status + ", body=hidden]";
    }
  }

  record Unanswered(AccountFailure failure) implements Reply {}
}
