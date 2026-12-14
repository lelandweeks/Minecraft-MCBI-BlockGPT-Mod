package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ChunkTimerTest {
  private static final ChunkPosition HOME = new ChunkPosition("minecraft:overworld", 0, 0);
  private static final ChunkPosition FIELD = new ChunkPosition("minecraft:overworld", 1, 0);
  private static final long START = 1_000_000_000L;

  @Test
  void timeGoesToTheChunkThePlayerIsInAtEachTick() {
    final var timer = new ChunkTimer();
    timer.start(START);

    timer.count(HOME, at(2));
    timer.count(HOME, at(4));
    timer.count(FIELD, at(5));
    timer.count(FIELD, at(9));

    assertEquals(List.of(new ChunkSeconds(HOME, 4), new ChunkSeconds(FIELD, 5)), timer.stop());
  }

  @Test
  void pausedTimeCountsNowhere() {
    final var timer = new ChunkTimer();
    timer.start(START);

    countEverySecond(timer, HOME, 1, 10);
    timer.skip(at(40));
    countEverySecond(timer, HOME, 41, 45);

    assertEquals(List.of(new ChunkSeconds(HOME, 15)), timer.stop());
  }

  @Test
  void writesAtMostOnceAMinuteAndKeepsPartsOfASecond() {
    final var timer = new ChunkTimer();
    timer.start(START);

    for (int second = 1; second < 60; second++) {
      assertEquals(Optional.empty(), timer.count(HOME, at(second)));
    }
    assertEquals(
        Optional.of(List.of(new ChunkSeconds(HOME, 60))), timer.count(HOME, atMillis(60_500)));
    for (int second = 61; second < 120; second++) {
      assertEquals(Optional.empty(), timer.count(HOME, atMillis(second * 1000 + 500)));
    }
    assertEquals(
        Optional.of(List.of(new ChunkSeconds(HOME, 60))), timer.count(HOME, atMillis(120_500)));
  }

  @Test
  void aGapLongerThanAFrozenGameAllowsCountsNowhere() {
    final var timer = new ChunkTimer();
    timer.start(START);

    timer.count(HOME, at(3));
    timer.count(HOME, at(3 + 30));
    timer.count(HOME, at(3 + 32));

    assertEquals(List.of(new ChunkSeconds(HOME, 5)), timer.stop());
  }

  @Test
  void aMinuteWithNoWholeSecondWritesNothing() {
    final var timer = new ChunkTimer();
    timer.start(START);

    for (int second = 1; second <= 61; second++) {
      assertEquals(Optional.empty(), timer.skip(at(second)));
    }
  }

  @Test
  void leavingTheWorldHandsOutWhatIsLeftOnce() {
    final var timer = new ChunkTimer();
    timer.start(START);
    countEverySecond(timer, HOME, 1, 70);
    countEverySecond(timer, FIELD, 71, 75);

    assertEquals(List.of(new ChunkSeconds(HOME, 10), new ChunkSeconds(FIELD, 5)), timer.stop());
    assertEquals(List.of(), timer.stop());
  }

  private static void countEverySecond(ChunkTimer timer, ChunkPosition chunk, int from, int to) {
    for (int second = from; second <= to; second++) {
      timer.count(chunk, at(second));
    }
  }

  private static long at(int seconds) {
    return START + Duration.ofSeconds(seconds).toNanos();
  }

  private static long atMillis(int millis) {
    return START + Duration.ofMillis(millis).toNanos();
  }
}
