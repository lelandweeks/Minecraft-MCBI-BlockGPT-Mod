package ai.mcbi.ask;

import ai.mcbi.Mcbi;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.Optional;

// Reads the stream to its end, since the event for an answer's pictures comes after its text.
public final class WholeAnswerReader {
  private final StringBuilder text = new StringBuilder();
  private Optional<String> answerId = Optional.empty();
  private boolean hasPictures;
  private boolean isTextWhole;

  private WholeAnswerReader() {}

  public static AskOutcome read(BufferedReader stream) throws IOException {
    final var reader = new WholeAnswerReader();
    try {
      for (String line = stream.readLine(); line != null; line = stream.readLine()) {
        final Optional<AskOutcome> outcome = reader.accept(line);
        if (outcome.isPresent()) {
          return outcome.get();
        }
      }
    } catch (IOException exception) {
      if (!reader.isTextWhole) {
        throw exception;
      }
      Mcbi.LOGGER.warn("The answer stream broke after the answer's text: {}", exception.toString());
    }
    if (reader.isTextWhole) {
      return reader.answered();
    }
    return AnswerReader.cutShort();
  }

  // Empty until the stream is done or the question has failed.
  private Optional<AskOutcome> accept(String line) {
    if (line.isBlank()) {
      return Optional.empty();
    }
    final Optional<AnswerEvent> event = OracleJson.parseEvent(line);
    if (event.isEmpty()) {
      return Optional.of(AnswerReader.notAnEvent());
    }
    switch (event.get()) {
      case AnswerEvent.AnswerId id -> answerId = Optional.of(id.id());
      case AnswerEvent.Text piece -> text.append(piece.text());
      case AnswerEvent.Pictures pictures -> hasPictures = true;
      case AnswerEvent.TextEnd textEnd -> isTextWhole = true;
      case AnswerEvent.End end -> {
        return Optional.of(answered());
      }
      case AnswerEvent.Error error -> {
        return Optional.of(isTextWhole ? answered() : AnswerReader.failed(error.code()));
      }
      case AnswerEvent.Action action -> {
        return Optional.of(new AskOutcome.Acted(action.action()));
      }
      case AnswerEvent.Other other -> {}
    }
    return Optional.empty();
  }

  private AskOutcome answered() {
    final var paragraphs =
        Paragraphs.split(text.toString()).stream().map(Markdown::toPlainText).toList();
    return paragraphs.isEmpty()
        ? new AskOutcome.Failed(Failure.ANSWER_FAILED)
        : new AskOutcome.AnsweredWhole(paragraphs, answerId, hasPictures);
  }
}
