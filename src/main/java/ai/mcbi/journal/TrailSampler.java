package ai.mcbi.journal;

import java.util.Optional;

// Picks the positions that make up the player's trail. Not thread-safe.
public final class TrailSampler {
  // In blocks, in a straight line. Close enough to show the path walked and few enough lines to
  // keep the log small.
  private static final long SPACING = 8;

  private Optional<Place> last = Optional.empty();
  private boolean isMovedByServer;

  // On joining a world. The next position is always a point.
  public void restart() {
    last = Optional.empty();
    isMovedByServer = false;
  }

  // The server set the player's position, as a teleport does. The next position is a point however
  // near it is.
  public void movedByServer() {
    isMovedByServer = true;
  }

  public boolean isPoint(Place position) {
    final boolean isPoint = last.isEmpty() || isFarEnough(last.get(), position);
    isMovedByServer = false;
    if (isPoint) {
      last = Optional.of(position);
    }
    return isPoint;
  }

  // A server that corrects the player to the same block again and again adds no points.
  private boolean isFarEnough(Place from, Place to) {
    if (!from.dimension().equals(to.dimension())) {
      return true;
    }
    final long x = (long) to.x() - from.x();
    final long y = (long) to.y() - from.y();
    final long z = (long) to.z() - from.z();
    final long distanceSquared = x * x + y * y + z * z;
    return isMovedByServer ? distanceSquared > 0 : distanceSquared >= SPACING * SPACING;
  }
}
