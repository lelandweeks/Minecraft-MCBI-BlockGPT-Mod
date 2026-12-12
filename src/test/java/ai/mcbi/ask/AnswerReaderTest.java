package ai.mcbi.ask;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import org.junit.jupiter.api.Test;

class AnswerReaderTest {
  private static final String SOURCES =
      "{\"type\":\"sources\",\"sources\":[{\"n\":1,\"title\":\"Obsidian\",\"kind\":\"wiki\"}]}";

  @Test
  void stopsReadingOnceTheFirstParagraphHasArrived() throws IOException {
    final var stream =
        stream(
            "{\"type\":\"spent\",\"usage\":{}}",
            SOURCES,
            text("Mine obsidian with a diam"),
            text("ond pickaxe [1].\\n\\nIt takes"),
            text(" 9.4 seconds [1]."),
            "{\"type\":\"answered\",\"usage\":{}}");

    assertEquals(
        new AskOutcome.Answered("Mine obsidian with a diamond pickaxe."),
        AnswerReader.read(stream));
    assertEquals(text(" 9.4 seconds [1]."), stream.readLine());
  }

  @Test
  void aShortAnswerEndsWithTheAnswer() throws IOException {
    assertEquals(
        new AskOutcome.Answered("No."),
        AnswerReader.read(stream(SOURCES, text("No [1]."), "{\"type\":\"answered\"}")));
    assertEquals(
        new AskOutcome.Answered("No."),
        AnswerReader.read(stream(text("No [1]."), "{\"type\":\"done\",\"stop_reason\":null}")));
  }

  @Test
  void ignoresEventsItHasNoUseFor() throws IOException {
    assertEquals(
        new AskOutcome.Answered("Yes."),
        AnswerReader.read(
            stream(
                "{\"type\":\"anvil-order\"}",
                "",
                "{\"type\":\"some-later-event\",\"text\":42}",
                text("Yes."),
                "{\"type\":\"done\"}")));
  }

  @Test
  void anErrorEventFailsTheQuestion() throws IOException {
    assertEquals(
        new AskOutcome.Failed(Failure.ANSWER_FAILED),
        AnswerReader.read(stream(text("Half"), "{\"type\":\"error\",\"error\":\"overloaded\"}")));
  }

  @Test
  void aStreamCutShortFailsTheQuestion() throws IOException {
    assertEquals(
        new AskOutcome.Failed(Failure.ANSWER_FAILED), AnswerReader.read(stream(text("Half an"))));
  }

  @Test
  void anEmptyAnswerFailsTheQuestion() throws IOException {
    assertEquals(
        new AskOutcome.Failed(Failure.ANSWER_FAILED),
        AnswerReader.read(stream(SOURCES, "{\"type\":\"done\"}")));
  }

  @Test
  void aLineThatIsNotAnEventFailsTheQuestion() throws IOException {
    assertEquals(
        new AskOutcome.Failed(Failure.UNEXPECTED),
        AnswerReader.read(stream("<html>Bad gateway</html>")));
    assertEquals(
        new AskOutcome.Failed(Failure.UNEXPECTED),
        AnswerReader.read(stream("{\"type\":\"text\",\"text\":7}")));
  }

  private static String text(String json) {
    return "{\"type\":\"text\",\"text\":\"" + json + "\"}";
  }

  private static BufferedReader stream(String... lines) {
    return new BufferedReader(new StringReader(String.join("\n", lines) + "\n"));
  }
}
