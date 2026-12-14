package ai.mcbi.journal;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

public final class ContainerPlaces {
  private static final Comparator<Place> ORDER =
      Comparator.comparingInt(Place::x).thenComparingInt(Place::z);

  private ContainerPlaces() {}

  // Both halves in the same order whichever half was opened, so either half's record replaces the
  // other's. stepX and stepZ point from the given half to the other one.
  public static List<Place> doubleChest(Place half, int stepX, int stepZ) {
    final var other = new Place(half.dimension(), half.x() + stepX, half.y(), half.z() + stepZ);
    return Stream.of(half, other).sorted(ORDER).toList();
  }
}
