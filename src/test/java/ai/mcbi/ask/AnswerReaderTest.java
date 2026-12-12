package ai.mcbi.ask;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AnswerReaderTest {
  private static final String SOURCES =
      "{\"type\":\"sources\",\"sources\":[{\"n\":1,\"title\":\"Obsidian\",\"kind\":\"wiki\"}]}";
  private static final String MOD_LIMIT = "{\"type\":\"error\",\"error\":\"mod-limit-reached\"}";

  @Test
  void keepsTheAnswerIdSentBeforeTheText() throws IOException {
    assertEquals(
        new AskOutcome.Answered("Yes.", Optional.of("Ab3-x_9")),
        AnswerReader.read(
            stream(answerId("Ab3-x_9"), SOURCES, text("Yes."), "{\"type\":\"done\"}")));
  }

  @Test
  void anAnswerWithoutAnIdHasNoId() throws IOException {
    assertEquals(
        answered("Yes."), AnswerReader.read(stream(SOURCES, text("Yes."), "{\"type\":\"done\"}")));
  }

  @Test
  void aMalformedAnswerIdCountsAsNoId() throws IOException {
    final String tooLong = "a".repeat(33);
    for (String id : new String[] {"", "has space", "../a", "é", tooLong}) {
      assertEquals(
          answered("Yes."),
          AnswerReader.read(stream(answerId(id), text("Yes."), "{\"type\":\"done\"}")),
          id);
    }
    assertEquals(
        answered("Yes."),
        AnswerReader.read(
            stream("{\"type\":\"answer_id\",\"id\":7}", text("Yes."), "{\"type\":\"done\"}")));
  }

  @Test
  void anAnswerIdAfterTheFirstParagraphIsIgnored() throws IOException {
    final var stream = stream(text("Yes.\\n\\nMore"), answerId("Ab3-x_9"), "{\"type\":\"done\"}");

    assertEquals(answered("Yes."), AnswerReader.read(stream));
    assertEquals(answerId("Ab3-x_9"), stream.readLine());
  }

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

    assertEquals(answered("Mine obsidian with a diamond pickaxe."), AnswerReader.read(stream));
    assertEquals(text(" 9.4 seconds [1]."), stream.readLine());
  }

  @Test
  void aShortAnswerEndsWithTheAnswer() throws IOException {
    assertEquals(
        answered("No."),
        AnswerReader.read(stream(SOURCES, text("No [1]."), "{\"type\":\"answered\"}")));
    assertEquals(
        answered("No."),
        AnswerReader.read(stream(text("No [1]."), "{\"type\":\"done\",\"stop_reason\":null}")));
  }

  @Test
  void ignoresEventsItHasNoUseFor() throws IOException {
    assertEquals(
        answered("Yes."),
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
  void theModLimitFailsTheQuestionWhereverItEndsTheStream() throws IOException {
    final var modLimit = new AskOutcome.Failed(Failure.MOD_LIMIT_REACHED);

    assertEquals(modLimit, AnswerReader.read(stream(answerId("Ab3-x_9"), MOD_LIMIT)));
    assertEquals(modLimit, AnswerReader.read(stream(MOD_LIMIT)));
    assertEquals(
        modLimit,
        AnswerReader.read(
            stream(
                answerId("Ab3-x_9"),
                "{\"type\":\"spent\",\"usage\":{}}",
                SOURCES,
                "{\"type\":\"error\",\"error\":\"mod-limit-reached\",\"usage\":{}}")));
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

  private static AskOutcome answered(String paragraph) {
    return new AskOutcome.Answered(paragraph, Optional.empty());
  }

  private static String answerId(String id) {
    return "{\"type\":\"answer_id\",\"id\":\"" + id + "\"}";
  }

  private static String text(String json) {
    return "{\"type\":\"text\",\"text\":\"" + json + "\"}";
  }

  private static BufferedReader stream(String... lines) {
    return new BufferedReader(new StringReader(String.join("\n", lines) + "\n"));
  }
}
