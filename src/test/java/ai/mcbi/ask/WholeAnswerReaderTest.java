package ai.mcbi.ask;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class WholeAnswerReaderTest {
  private static final String ID = "{\"type\":\"answer_id\",\"id\":\"abc\"}";
  private static final String TEXT_END = "{\"type\":\"answered\",\"usage\":{}}";
  private static final String DONE = "{\"type\":\"done\"}";
  private static final AskOutcome PLAIN_YES =
      new AskOutcome.AnsweredWhole(List.of("Yes."), Optional.of("abc"), false);
  private static final AskOutcome YES_WITH_PICTURES =
      new AskOutcome.AnsweredWhole(List.of("Yes."), Optional.of("abc"), true);

  @Test
  void everyParagraphIsReadAndListItemsKeepTheirMarkers() throws IOException {
    assertEquals(
        new AskOutcome.AnsweredWhole(
            List.of("Two steps are needed.", "1. Craft it.", "2. Place it.", "That is all."),
            Optional.of("abc"),
            false),
        read(
            ID,
            text("Two steps\\nare **needed** [1].\\n\\n1. Craft"),
            text(" it.\\n2. Place it.\\n\\nThat is all."),
            TEXT_END,
            DONE));
  }

  @Test
  void eachPictureEventMeansTheAnswerHasPictures() throws IOException {
    for (String type : List.of("blocks", "query", "making", "making-object", "anvil-order")) {
      final String event = "{\"type\":\"" + type + "\"}";
      assertEquals(YES_WITH_PICTURES, read(ID, event, text("Yes."), TEXT_END, DONE), type);
      assertEquals(YES_WITH_PICTURES, read(ID, text("Yes."), TEXT_END, event, DONE), type);
    }
  }

  @Test
  void otherEventsDoNotMeanPictures() throws IOException {
    assertEquals(
        PLAIN_YES,
        read(
            ID,
            "{\"type\":\"sources\",\"sources\":[]}",
            "{\"type\":\"some-later-event\"}",
            text("Yes."),
            TEXT_END,
            DONE));
  }

  @Test
  void aStreamCutAfterTheTextStillAnswers() throws IOException {
    assertEquals(PLAIN_YES, read(ID, text("Yes."), TEXT_END));
    assertEquals(PLAIN_YES, read(ID, text("Yes."), TEXT_END, "{\"type\":\"error\"}"));
  }

  @Test
  void aStreamCutInsideTheTextFails() throws IOException {
    final var failed = new AskOutcome.Failed(Failure.ANSWER_FAILED);
    assertEquals(failed, read(ID, text("Yes.\\n\\nAnd ha")));
    assertEquals(failed, read(ID, text("Yes."), "{\"type\":\"error\",\"error\":\"overloaded\"}"));
    assertEquals(failed, read(ID, TEXT_END, DONE));
  }

  @Test
  void aWorldActionIsRead() throws IOException {
    assertEquals(
        new AskOutcome.Acted(new WorldAction.LastDeath()),
        read("{\"type\":\"world_action\",\"action\":\"last_death\",\"args\":{}}"));
  }

  private static AskOutcome read(String... lines) throws IOException {
    return WholeAnswerReader.read(
        new BufferedReader(new StringReader(String.join("\n", lines) + "\n")));
  }

  private static String text(String json) {
    return "{\"type\":\"text\",\"text\":\"" + json + "\"}";
  }
}
