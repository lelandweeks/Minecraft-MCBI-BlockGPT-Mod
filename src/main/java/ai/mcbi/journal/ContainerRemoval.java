package ai.mcbi.journal;

// Anti-xray plugins send a hidden block as stone or ore, but only while opaque blocks cover all six
// of its sides, and some hide containers until the player comes near. So a container counts as
// gone only when its place is near the player and open to view.
public final class ContainerRemoval {
  // Chosen: a few blocks past reach, where anti-xray plugins that hide containers by distance have
  // revealed them.
  private static final double CHECK_DISTANCE = 8;

  private ContainerRemoval() {}

  public static boolean isGone(PlaceView view) {
    if (view.hasContainer() || view.distance() > CHECK_DISTANCE) {
      return false;
    }
    return !view.isPlaceOpaque() || view.hasOpenNeighbor();
  }
}
