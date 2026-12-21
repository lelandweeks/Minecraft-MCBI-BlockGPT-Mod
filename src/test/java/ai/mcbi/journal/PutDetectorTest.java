package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class PutDetectorTest {
  private static final String STONE = "minecraft:stone";
  private static final String DIAMOND = "minecraft:diamond";
  private static final int SETTLE_TICKS = 40;

  private final PutDetector detector = new PutDetector();

  @Test
  void lookingAndTakingAreNotPuts() {
    look(Map.of(), Map.of(STONE, 64));
    look(Map.of(DIAMOND, 9), Map.of(STONE, 64));
    look(Map.of(DIAMOND, 4), Map.of(STONE, 64, DIAMOND, 5));

    assertFalse(detector.hasPut());
  }

  @Test
  void anItemPutInCountsWhenTheContainerCloses() {
    look(Map.of(), Map.of(STONE, 64));
    look(Map.of(STONE, 10), Map.of(STONE, 54));

    assertTrue(detector.hasPut());
  }

  @Test
  void aPutTheServerRefusesDoesNotCount() {
    look(Map.of(), Map.of(STONE, 64));
    look(Map.of(STONE, 64), Map.of());
    look(Map.of(), Map.of(STONE, 64));

    assertFalse(detector.hasPut());
  }

  @Test
  void aTakeTheServerRefusesIsNotAPut() {
    look(Map.of(DIAMOND, 9), Map.of());
    look(Map.of(), Map.of(DIAMOND, 9));
    look(Map.of(), Map.of(DIAMOND, 9));
    look(Map.of(DIAMOND, 9), Map.of());

    assertFalse(detector.hasPut());
  }

  @Test
  void movingAnItemJustPutInToAnotherSlotStillCounts() {
    look(Map.of(), Map.of(DIAMOND, 1));
    look(Map.of(DIAMOND, 1), Map.of());
    look(Map.of(), Map.of(DIAMOND, 1));
    look(Map.of(DIAMOND, 1), Map.of());

    assertTrue(detector.hasPut());
  }

  @Test
  void puttingBackMoreThanWasTakenCounts() {
    look(Map.of(DIAMOND, 9), Map.of(DIAMOND, 1));
    look(Map.of(), Map.of(DIAMOND, 10));
    look(Map.of(DIAMOND, 10), Map.of());

    assertTrue(detector.hasPut());
  }

  @Test
  void anItemThatStaysCountsWhileTheContainerIsStillOpen() {
    look(Map.of(), Map.of(STONE, 64));
    boolean isKept = false;
    for (int tick = 0; tick < SETTLE_TICKS; tick++) {
      assertFalse(isKept);
      isKept = look(Map.of(STONE, 64), Map.of());
    }

    assertTrue(isKept);
  }

  @Test
  void aPutAfterTakingMoreOfTheSameItemCounts() {
    look(Map.of(STONE, 64), Map.of());
    for (int tick = 0; tick <= SETTLE_TICKS; tick++) {
      look(Map.of(), Map.of(STONE, 64));
    }
    look(Map.of(STONE, 3), Map.of(STONE, 61));

    assertTrue(detector.hasPut());
  }

  @Test
  void whatAHopperOrAnotherPlayerAddsDoesNotCount() {
    look(Map.of(), Map.of(STONE, 64));
    look(Map.of(STONE, 5), Map.of(STONE, 64));
    look(Map.of(STONE, 5, DIAMOND, 1), Map.of(STONE, 63));

    assertFalse(detector.hasPut());
  }

  private boolean look(Map<String, Integer> inContainer, Map<String, Integer> onPlayer) {
    return detector.look(inContainer, onPlayer);
  }
}
