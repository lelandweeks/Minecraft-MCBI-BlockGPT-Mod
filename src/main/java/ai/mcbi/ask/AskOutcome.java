package ai.mcbi.ask;

import java.time.Duration;
import java.util.Optional;

/** How a question ended: with the answer's first paragraph, or with a failure to show instead. */
public sealed interface AskOutcome {
  // answerId is empty when mcbi.ai sent no valid id.
  record Answered(String paragraph, Optional<String> answerId) implements AskOutcome {}

  /** {@code retryAfter} is the site's Retry-After, where it sent one. */
  record Failed(Failure failure, Optional<Duration> retryAfter) implements AskOutcome {
    public Failed(Failure failure) {
      this(failure, Optional.empty());
    }
  }
}
