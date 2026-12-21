package ai.mcbi.answers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PositionTest {
  @Test
  void withoutAHeightTheHeightIsATilde() {
    assertEquals(
        new ChatText.Translated(
            "mcbi.answers.position",
            new ChatText.Plain(240),
            new ChatText.Plain("~"),
            new ChatText.Plain(-176)),
        Position.describe(240, -176));
  }

  @Test
  void aKnownHeightIsShown() {
    assertEquals(
        new ChatText.Translated(
            "mcbi.answers.position",
            new ChatText.Plain(-4),
            new ChatText.Plain(70),
            new ChatText.Plain(8)),
        Position.describe(-4, 70, 8));
  }
}
