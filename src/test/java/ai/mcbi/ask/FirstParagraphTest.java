package ai.mcbi.ask;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class FirstParagraphTest {
  @Test
  void waitsWhileTheFirstParagraphMayContinue() {
    assertEquals(Optional.empty(), FirstParagraph.ofPartial("Obsidian takes 9.4 seconds"));
    assertEquals(Optional.empty(), FirstParagraph.ofPartial("Obsidian takes 9.4 seconds.\n"));
  }

  @Test
  void endsAtABlankLine() {
    assertEquals(
        Optional.of("Use a diamond pickaxe [1]."),
        FirstParagraph.ofPartial("Use a diamond pickaxe [1].\n\nIt takes"));
  }

  @Test
  void endsWhereAListStartsWithoutABlankLine() {
    assertEquals(
        Optional.of("A zombie has these stats."),
        FirstParagraph.ofPartial("A zombie has these stats.\n- **Health:** 20 [2]"));
    assertEquals(
        Optional.of("Craft it in two steps."),
        FirstParagraph.ofPartial("Craft it in two steps.\n1. "));
  }

  @Test
  void waitsUntilAnArrivingLineIsClearlyAListItem() {
    assertEquals(Optional.empty(), FirstParagraph.ofPartial("Craft it in two steps.\n1"));
  }

  @Test
  void joinsTheLinesOfOneParagraphWithSpaces() {
    assertEquals(
        Optional.of("First line second line."),
        FirstParagraph.ofPartial("\n\nFirst line\nsecond line.\n\n"));
  }

  @Test
  void anAnswerOpeningWithAListItemIsThatItem() {
    assertEquals(
        Optional.of("**Health:** 20 [2]"),
        FirstParagraph.ofPartial("- **Health:** 20 [2]\n- **Armor"));
  }

  @Test
  void aWholeAnswerShorterThanAParagraphIsAllOfIt() {
    assertEquals(Optional.of("Yes [1]."), FirstParagraph.ofWhole("Yes [1]."));
    assertEquals(Optional.empty(), FirstParagraph.ofWhole("\n \n"));
  }
}
