package ai.mcbi.sync;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class SyncProgressTest {
  // Five lines of 100 bytes each after byte 1000, then other computers' lines up to byte 2000.
  private static final PendingLines FIVE_LINES =
      new PendingLines(List.of(1100L, 1200L, 1300L, 1400L, 1500L), List.of(), 1000, 2000);
  private static final SyncProgress AT_TEN = new SyncProgress(10, 10, 1000);

  @Test
  void aConfirmedSendMovesPastItsLines() {
    assertEquals(new SyncProgress(13, 13, 1300), AT_TEN.withSent(3).confirm(13, FIVE_LINES));
    assertEquals(new SyncProgress(15, 15, 2000), AT_TEN.withSent(5).confirm(15, FIVE_LINES));
  }

  @Test
  void aSendThatNeverArrivedStaysPending() {
    assertEquals(AT_TEN, AT_TEN.withSent(3).confirm(10, FIVE_LINES));
  }

  @Test
  void onlyCountsBetweenConfirmedAndSentAreExplained() {
    final SyncProgress progress = AT_TEN.withSent(3).withSent(1);

    assertFalse(progress.explains(9));
    assertTrue(progress.explains(10));
    assertTrue(progress.explains(13));
    assertFalse(progress.explains(14));
  }
}
