package ai.mcbi.answers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class GroundDistanceTest {
  @Test
  void measuresAsLocateDoesRoundingDown() {
    assertEquals(5, GroundDistance.measureLikeLocate(0, 0, 3, 4));
    assertEquals(3, GroundDistance.measureLikeLocate(0, 0, 2, 3));
    assertEquals(7, GroundDistance.measureLikeLocate(10, 10, 5, 5));
    assertEquals(0, GroundDistance.measureLikeLocate(-8, 8, -8, 8));
  }

  @Test
  void farPositionsDoNotOverflow() {
    assertEquals(60_000_000, GroundDistance.measureLikeLocate(-30_000_000, 0, 30_000_000, 0));
  }
}
