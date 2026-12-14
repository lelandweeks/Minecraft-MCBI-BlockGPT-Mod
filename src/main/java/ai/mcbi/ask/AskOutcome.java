package ai.mcbi.ask;

import java.time.Duration;
import java.util.Optional;

public sealed interface AskOutcome {
  // answerId is empty when mcbi.ai sent no id or a malformed one.
  record Answered(String paragraph, Optional<String> answerId) implements AskOutcome {}

  // Instead of text, BlockGPT asked for an answer from the journal.
  record Acted(WorldAction action) implements AskOutcome {}

  record Failed(Failure failure, Optional<Duration> retryAfter) implements AskOutcome {
    public Failed(Failure failure) {
      this(failure, Optional.empty());
    }
  }
}
