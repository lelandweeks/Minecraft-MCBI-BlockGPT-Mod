package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ContainerRemovalTest {
  private static final double NEAR = 3;
  private static final double FAR = 20;

  @Test
  void containerStillThereIsKept() {
    assertFalse(ContainerRemoval.isGone(new PlaceView(NEAR, true, false, true)));
  }

  @Test
  void brokenContainerLeavingAirIsGone() {
    assertTrue(ContainerRemoval.isGone(new PlaceView(NEAR, false, false, true)));
  }

  @Test
  void containerReplacedByAnOpaqueBlockOpenToViewIsGone() {
    assertTrue(ContainerRemoval.isGone(new PlaceView(NEAR, false, true, true)));
  }

  @Test
  void containerSentAsStoneWhileFullyCoveredIsKeptForAntiXray() {
    assertFalse(ContainerRemoval.isGone(new PlaceView(NEAR, false, true, false)));
  }

  @Test
  void containerHiddenFarFromThePlayerIsKeptForAntiXray() {
    assertFalse(ContainerRemoval.isGone(new PlaceView(FAR, false, true, true)));
    assertFalse(ContainerRemoval.isGone(new PlaceView(FAR, false, false, true)));
  }
}
