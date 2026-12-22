package ai.mcbi.ask;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

public sealed interface AskOutcome {
  // The first paragraph. answerId is empty when mcbi.ai sent no id or a malformed one.
  record Answered(String paragraph, Optional<String> answerId) implements AskOutcome {}

  // hasPictures is whether mcbi.ai draws pictures or tables with the answer.
  record AnsweredWhole(List<String> paragraphs, Optional<String> answerId, boolean hasPictures)
      implements AskOutcome {
    public AnsweredWhole {
      paragraphs = List.copyOf(paragraphs);
    }
  }

  // Instead of text, BlockGPT asked for an answer from the journal.
  record Acted(WorldAction action) implements AskOutcome {}

  record Failed(Failure failure, Optional<Duration> retryAfter) implements AskOutcome {
    public Failed(Failure failure) {
      this(failure, Optional.empty());
    }
  }
}
