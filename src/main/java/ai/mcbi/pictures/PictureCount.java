package ai.mcbi.pictures;

import java.util.Optional;

// Counts how long the player holds still in front of a portal. Runs once a tick.
public final class PictureCount {
  // Set by the game.
  private static final int TICKS_PER_SECOND = 20;

  // The requirement's: 3 seconds to a picture, and 2 to read that it was taken.
  static final int HOLD_TICKS = 3 * TICKS_PER_SECOND;
  static final int TAKEN_TICKS = 2 * TICKS_PER_SECOND;

  private Optional<PortalBox> portal = Optional.empty();
  private int stillTicks;
  private int takenTicksLeft;

  // Empty while no portal without a picture is near.
  public Optional<PictureHint> tick(Optional<Seen> seen, boolean isStill) {
    final Optional<PortalBox> current =
        seen.filter(near -> near.sight() == PortalSight.LOOKED_AT).map(Seen::portal);
    stillTicks = current.isPresent() && isStill && current.equals(portal) ? stillTicks + 1 : 0;
    portal = current;
    if (takenTicksLeft > 0) {
      takenTicksLeft--;
      return Optional.of(new PictureHint.Taken());
    }
    return seen.map(near ->
        switch (near.sight()) {
          case TOO_CLOSE -> new PictureHint.StepBack();
          case NOT_LOOKED_AT -> new PictureHint.LookAtIt();
          case LOOKED_AT -> new PictureHint.HoldStill(secondsLeft());
        });
  }

  // The portal to take a picture of now.
  public Optional<PortalBox> due() {
    return portal.filter(box -> stillTicks >= HOLD_TICKS);
  }

  public void taken() {
    portal = Optional.empty();
    stillTicks = 0;
    takenTicksLeft = TAKEN_TICKS;
  }

  // As when a screen opens, or the player leaves the portal they had a picture taken of.
  public void stop() {
    portal = Optional.empty();
    stillTicks = 0;
    takenTicksLeft = 0;
  }

  // Rounded up, and 1 until the picture is taken.
  private int secondsLeft() {
    return Math.max(1, (HOLD_TICKS - stillTicks + TICKS_PER_SECOND - 1) / TICKS_PER_SECOND);
  }

  public record Seen(PortalBox portal, PortalSight sight) {}
}
