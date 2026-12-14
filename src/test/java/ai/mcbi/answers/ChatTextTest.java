package ai.mcbi.answers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class ChatTextTest {
  private static final ChatText OVERWORLD = new ChatText.Translated("mcbi.dimension.overworld");
  private static final ChatText NETHER = new ChatText.Translated("mcbi.dimension.the_nether");
  private static final ChatText END = new ChatText.Translated("mcbi.dimension.the_end");

  @Test
  void oneItemStandsAlone() {
    assertEquals(NETHER, ChatText.joined(List.of(NETHER)));
  }

  @Test
  void twoItemsAreJoinedWithAnd() {
    assertEquals(
        new ChatText.Translated("mcbi.answers.list_last", OVERWORLD, NETHER),
        ChatText.joined(List.of(OVERWORLD, NETHER)));
  }

  @Test
  void threeItemsAreJoinedWithACommaThenAnd() {
    assertEquals(
        new ChatText.Translated(
            "mcbi.answers.list_more",
            OVERWORLD,
            new ChatText.Translated("mcbi.answers.list_last", NETHER, END)),
        ChatText.joined(List.of(OVERWORLD, NETHER, END)));
  }
}
