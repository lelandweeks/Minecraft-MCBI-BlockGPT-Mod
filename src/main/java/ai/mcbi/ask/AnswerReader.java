package ai.mcbi.ask;

import ai.mcbi.Mcbi;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.Optional;

/**
 * Reads the answer stream line by line and stops as soon as the first paragraph is known, so the
 * caller can close the connection before the rest is written.
 */
public final class AnswerReader {
  private final StringBuilder text = new StringBuilder();
  private Optional<String> answerId = Optional.empty();

  /** Reads until the first paragraph has arrived or the stream has ended. */
  public static AskOutcome read(BufferedReader stream) throws IOException {
    final var reader = new AnswerReader();
    for (String line = stream.readLine(); line != null; line = stream.readLine()) {
      final Optional<AskOutcome> outcome = reader.accept(line);
      if (outcome.isPresent()) {
        return outcome.get();
      }
    }
    Mcbi.LOGGER.warn("The answer stream ended before the answer did");
    return new AskOutcome.Failed(Failure.ANSWER_FAILED);
  }

  /** The outcome once this line decides it; empty while the first paragraph is still arriving. */
  public Optional<AskOutcome> accept(String line) {
    if (line.isBlank()) {
      return Optional.empty();
    }
    final Optional<AnswerEvent> event = OracleJson.parseEvent(line);
    if (event.isEmpty()) {
      Mcbi.LOGGER.warn("The answer stream sent a line that is not an event");
      return Optional.of(new AskOutcome.Failed(Failure.UNEXPECTED));
    }
    return switch (event.get()) {
      case AnswerEvent.AnswerId id -> keep(id.id());
      case AnswerEvent.Text piece -> append(piece.text());
      case AnswerEvent.End _ -> Optional.of(ended());
      case AnswerEvent.Error error -> Optional.of(failed(error.code()));
      case AnswerEvent.Other _ -> Optional.empty();
    };
  }

  private Optional<AskOutcome> keep(String id) {
    answerId = Optional.of(id);
    return Optional.empty();
  }

  private Optional<AskOutcome> append(String piece) {
    text.append(piece);
    return FirstParagraph.ofPartial(text.toString()).map(this::answered);
  }

  private AskOutcome ended() {
    return FirstParagraph.ofWhole(text.toString())
        .map(this::answered)
        .orElseGet(() -> new AskOutcome.Failed(Failure.ANSWER_FAILED));
  }

  private static AskOutcome failed(String code) {
    Mcbi.LOGGER.warn("BlockGPT failed the question with error {}", code);
    return new AskOutcome.Failed(Failure.ANSWER_FAILED);
  }

  private AskOutcome answered(String paragraph) {
    return new AskOutcome.Answered(Markdown.toPlainText(paragraph), answerId);
  }
}
