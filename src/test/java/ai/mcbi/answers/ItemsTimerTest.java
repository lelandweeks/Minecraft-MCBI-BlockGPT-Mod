package ai.mcbi.answers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ai.mcbi.journal.Place;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class ItemsTimerTest {
  private static final String OVERWORLD = "minecraft:overworld";
  private static final Place ITEMS = new Place(OVERWORLD, 12, 64, -8);

  @Test
  void aCountingTimerShowsOnlyTheTime() {
    final var timer = new ItemsTimer(Duration.ofSeconds(298), true, ITEMS);

    assertEquals(List.of(new ChatText.Plain("4:58")), timer.describe(OVERWORLD));
    assertEquals(
        List.of(new ChatText.Plain("0:07")),
        new ItemsTimer(Duration.ofSeconds(7), true, ITEMS).describe(OVERWORLD));
  }

  @Test
  void aPausedTimerSaysWhy() {
    final var timer = new ItemsTimer(Duration.ofMinutes(5), false, ITEMS);
    final var paused =
        new ChatText.Translated("mcbi.items_timer.paused", new ChatText.Plain("5:00"));

    assertEquals(
        List.of(paused, new ChatText.Translated("mcbi.items_timer.not_loaded")),
        timer.describe(OVERWORLD));
    assertEquals(
        List.of(
            paused,
            new ChatText.Translated(
                "mcbi.items_timer.elsewhere", new ChatText.Translated("mcbi.dimension.overworld"))),
        timer.describe("minecraft:the_nether"));
  }
}
