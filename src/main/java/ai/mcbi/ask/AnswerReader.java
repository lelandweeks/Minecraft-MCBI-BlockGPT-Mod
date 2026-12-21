package ai.mcbi.ask;

import ai.mcbi.Mcbi;
import ai.mcbi.account.AccountJson;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.Optional;

// Stops at the first paragraph or a world action, so the caller can close the connection before
// the rest is sent.
public final class AnswerReader {
  private final StringBuilder text = new StringBuilder();
  private Optional<String> answerId = Optional.empty();

  public static AskOutcome read(BufferedReader stream) throws IOException {
    final var reader = new AnswerReader();
    for (String line = stream.readLine(); line != null; line = stream.readLine()) {
      final Optional<AskOutcome> outcome = reader.accept(line);
      if (outcome.isPresent()) {
        return outcome.get();
      }
    }
    return cutShort();
  }

  static AskOutcome cutShort() {
    Mcbi.LOGGER.warn("The answer stream ended before the answer did");
    return new AskOutcome.Failed(Failure.ANSWER_FAILED);
  }

  static AskOutcome notAnEvent() {
    Mcbi.LOGGER.warn("The answer stream sent a line that is not an event");
    return new AskOutcome.Failed(Failure.UNEXPECTED);
  }

  // Empty until the first paragraph is complete or the question has failed.
  public Optional<AskOutcome> accept(String line) {
    if (line.isBlank()) {
      return Optional.empty();
    }
    final Optional<AnswerEvent> event = OracleJson.parseEvent(line);
    if (event.isEmpty()) {
      return Optional.of(notAnEvent());
    }
    return switch (event.get()) {
      case AnswerEvent.AnswerId id -> keep(id.id());
      case AnswerEvent.Text piece -> append(piece.text());
      case AnswerEvent.TextEnd textEnd -> Optional.of(ended());
      case AnswerEvent.End end -> Optional.of(ended());
      case AnswerEvent.Error error -> Optional.of(failed(error.code()));
      case AnswerEvent.Action action -> Optional.of(new AskOutcome.Acted(action.action()));
      case AnswerEvent.Pictures pictures -> Optional.empty();
      case AnswerEvent.Other other -> Optional.empty();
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

  static AskOutcome failed(String code) {
    Mcbi.LOGGER.warn(
        "BlockGPT failed the question with error {}", AccountJson.loggedName(Optional.of(code)));
    return new AskOutcome.Failed(Failure.forStreamError(code));
  }

  private AskOutcome answered(String paragraph) {
    return new AskOutcome.Answered(Markdown.toPlainText(paragraph), answerId);
  }
}
