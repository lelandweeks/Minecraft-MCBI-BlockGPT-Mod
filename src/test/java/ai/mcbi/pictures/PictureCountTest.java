package ai.mcbi.pictures;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PictureCountTest {
  private static final PortalBox PORTAL =
      new PortalBox("minecraft:overworld", 104, 64, -212, 105, 66, -212);
  private static final PortalBox OTHER =
      new PortalBox("minecraft:overworld", 110, 64, -212, 111, 66, -212);

  private final PictureCount count = new PictureCount();

  @Test
  void countsDownWhileThePlayerHoldsStill() {
    look(true);
    final List<Optional<PictureHint>> shown = new ArrayList<>();
    for (int second = 0; second < 3; second++) {
      shown.add(hold(second == 0 ? 1 : 20));
    }
    assertEquals(List.of(holdStill(3), holdStill(2), holdStill(1)), shown);
    assertEquals(Optional.empty(), count.due());
    hold(19);
    assertEquals(Optional.of(PORTAL), count.due());
  }

  @Test
  void movingOrLookingAwayStartsTheCountAgain() {
    look(true);
    hold(PictureCount.HOLD_TICKS - 1);
    assertEquals(holdStill(3), look(false));

    hold(PictureCount.HOLD_TICKS - 1);
    assertEquals(
        Optional.of(new PictureHint.LookAtIt()), count.tick(seen(PortalSight.NOT_LOOKED_AT), true));
    assertEquals(holdStill(3), look(true));
    assertEquals(Optional.empty(), count.due());
  }

  @Test
  void anotherPortalStartsTheCountAgain() {
    look(true);
    hold(PictureCount.HOLD_TICKS - 1);
    count.tick(Optional.of(new PictureCount.Seen(OTHER, PortalSight.LOOKED_AT)), true);
    assertEquals(Optional.empty(), count.due());
  }

  @Test
  void aPictureTakenShowsForTwoSeconds() {
    look(true);
    hold(PictureCount.HOLD_TICKS);
    count.taken();
    assertEquals(Optional.empty(), count.due());
    for (int tick = 0; tick < PictureCount.TAKEN_TICKS; tick++) {
      assertEquals(Optional.of(new PictureHint.Taken()), count.tick(Optional.empty(), true));
    }
    assertEquals(Optional.empty(), count.tick(Optional.empty(), true));
  }

  @Test
  void tooCloseSaysToStepBack() {
    assertEquals(
        Optional.of(new PictureHint.StepBack()), count.tick(seen(PortalSight.TOO_CLOSE), true));
  }

  private Optional<PictureHint> hold(int ticks) {
    Optional<PictureHint> shown = Optional.empty();
    for (int tick = 0; tick < ticks; tick++) {
      shown = look(true);
    }
    return shown;
  }

  private Optional<PictureHint> look(boolean isStill) {
    return count.tick(seen(PortalSight.LOOKED_AT), isStill);
  }

  private static Optional<PictureCount.Seen> seen(PortalSight sight) {
    return Optional.of(new PictureCount.Seen(PORTAL, sight));
  }

  private static Optional<PictureHint> holdStill(int seconds) {
    return Optional.of(new PictureHint.HoldStill(seconds));
  }
}
