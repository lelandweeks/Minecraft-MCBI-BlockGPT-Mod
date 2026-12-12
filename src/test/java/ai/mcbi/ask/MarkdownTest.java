package ai.mcbi.ask;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class MarkdownTest {
  @Test
  void removesCitationsWithTheSpaceBeforeThem() {
    assertEquals(
        "Obsidian's hardness is 50.", Markdown.toPlainText("Obsidian's hardness is 50 [9]."));
    assertEquals("It takes 10 seconds.", Markdown.toPlainText("It takes 10 seconds [2][1]."));
  }

  @Test
  void keepsEditionMarkers() {
    assertEquals("[JE] 190 and [BE] 191.", Markdown.toPlainText("[JE] 190 [2] and [BE] 191 [3]."));
  }

  @Test
  void unwrapsBoldAndCode() {
    assertEquals("Health: 20", Markdown.toPlainText("**Health:** 20 [2]"));
    assertEquals("Run /give @s stone [1]", Markdown.toPlainText("Run `/give @s stone [1]`"));
  }

  @Test
  void leavesOtherCharactersAsTheyAre() {
    assertEquals("2 * 3 = 6", Markdown.toPlainText("2 * 3 = 6"));
  }
}
