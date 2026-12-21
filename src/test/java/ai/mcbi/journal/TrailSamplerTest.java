package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TrailSamplerTest {
  private static final String OVERWORLD = "minecraft:overworld";
  private static final String NETHER = "minecraft:the_nether";

  private final TrailSampler trail = new TrailSampler();

  @Test
  void aPointIsTakenEightBlocksInAStraightLineFromTheLast() {
    assertTrue(trail.isPoint(at(0, 64, 0)));

    assertFalse(trail.isPoint(at(7, 64, 0)));
    // The square root of 5*5 + 4*4 + 4*4 is 7.5, and of 5*5 + 5*5 + 4*4 it is 8.1.
    assertFalse(trail.isPoint(at(5, 68, 4)));
    assertTrue(trail.isPoint(at(5, 69, 4)));
    assertFalse(trail.isPoint(at(1, 64, 0)));
    assertTrue(trail.isPoint(at(-3, 69, 4)));
  }

  @Test
  void walkingInCirclesNearTheLastPointAddsNone() {
    trail.isPoint(at(0, 64, 0));

    for (int step = 0; step < 100; step++) {
      assertFalse(trail.isPoint(at(step % 7, 64, 0)));
    }
  }

  @Test
  void aDimensionChangeIsAlwaysAPoint() {
    trail.isPoint(at(0, 64, 0));

    assertTrue(trail.isPoint(new Place(NETHER, 0, 64, 0)));
  }

  @Test
  void aShortTeleportIsAPoint() {
    trail.isPoint(at(0, 64, 0));
    trail.movedByServer();

    assertTrue(trail.isPoint(at(2, 64, 0)));
    assertFalse(trail.isPoint(at(3, 64, 0)));
  }

  @Test
  void aServerHoldingThePlayerInPlaceAddsNoPoints() {
    trail.isPoint(at(0, 64, 0));
    trail.movedByServer();

    assertFalse(trail.isPoint(at(0, 64, 0)));
  }

  @Test
  void theFirstPositionInAWorldIsAPoint() {
    trail.isPoint(at(0, 64, 0));
    trail.restart();

    assertTrue(trail.isPoint(at(0, 64, 0)));
  }

  private static Place at(int x, int y, int z) {
    return new Place(OVERWORLD, x, y, z);
  }
}
