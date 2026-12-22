package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class PauseTimerTest {
  private static final Instant START = Instant.parse("2026-12-13T10:00:00Z");

  private final PauseTimer timer = new PauseTimer();

  @Test
  void onlyPausedTimeCountsInWholeSeconds() {
    tick(false, 0);
    tick(true, 1_000);
    tick(true, 5_000);
    tick(false, 8_900);
    tick(false, 60_000);
    tick(true, 61_000);
    tick(false, 63_000);

    assertEquals(9, timer.wholeSeconds());
  }

  @Test
  void aClockSetBackTakesNothingAway() {
    tick(true, 10_000);
    tick(true, 12_000);
    tick(true, 1_000);
    tick(false, 3_000);

    assertEquals(4, timer.wholeSeconds());
  }

  @Test
  void aNewSessionStartsAtZero() {
    tick(true, 0);
    tick(true, 5_000);
    timer.start();
    tick(false, 90_000);

    assertEquals(0, timer.wholeSeconds());
  }

  private void tick(boolean isPaused, long atMillis) {
    timer.tick(isPaused, START.plusMillis(atMillis));
  }
}
