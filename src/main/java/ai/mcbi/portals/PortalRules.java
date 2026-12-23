package ai.mcbi.portals;

import ai.mcbi.journal.Place;
import java.util.Collection;
import java.util.Comparator;
import java.util.Optional;

// The game's rules for nether portals, read in its code and the same in 1.21.11 and 26.1 to 26.4.
// They hold for the Overworld and the Nether.
final class PortalRules {
  static final String OVERWORLD = "minecraft:overworld";
  static final String NETHER = "minecraft:the_nether";

  // coordinate_scale in the_nether.json; the Overworld's is 1.
  private static final int NETHER_SCALE = 8;

  // NETHER_PORTAL_RADIUS and OVERWORLD_PORTAL_RADIUS in PortalForcer.
  private static final int NETHER_SEARCH_RADIUS = 16;
  private static final int OVERWORLD_SEARCH_RADIUS = 128;

  // The heights PortalForcer.createPortal gives a portal's lowest block: above solid ground, and
  // with four blocks over it below the top of the dimension, logical_height above its min_y.
  private static final int NETHER_LOWEST = 1;
  private static final int NETHER_HIGHEST = 123;
  private static final int OVERWORLD_LOWEST = -63;
  private static final int OVERWORLD_HIGHEST = 315;

  private static final double BLOCK_CENTER = 0.5;

  private PortalRules() {}

  static boolean isNether(Place place) {
    return place.dimension().equals(NETHER);
  }

  // Where the game looks for a portal when a player standing in the middle of the block goes
  // through, as NetherPortalBlock.getPortalDestination works it out.
  static Place otherSide(Place place) {
    final double scale = isNether(place) ? NETHER_SCALE : 1.0 / NETHER_SCALE;
    return new Place(
        isNether(place) ? OVERWORLD : NETHER,
        (int) Math.floor((place.x() + BLOCK_CENTER) * scale),
        place.y(),
        (int) Math.floor((place.z() + BLOCK_CENTER) * scale));
  }

  static Place withinHeights(Place place) {
    final int y =
        isNether(place)
            ? Math.clamp(place.y(), NETHER_LOWEST, NETHER_HIGHEST)
            : Math.clamp(place.y(), OVERWORLD_LOWEST, OVERWORLD_HIGHEST);
    return new Place(place.dimension(), place.x(), y, place.z());
  }

  // The portal PortalForcer.findClosestPortalPosition picks for target.
  static Optional<Place> closest(Place target, Collection<Place> portals) {
    final int radius = isNether(target) ? NETHER_SEARCH_RADIUS : OVERWORLD_SEARCH_RADIUS;
    return portals.stream()
        .filter(portal -> portal.dimension().equals(target.dimension()))
        .filter(portal ->
            Math.abs(portal.x() - target.x()) <= radius
                && Math.abs(portal.z() - target.z()) <= radius)
        .min(
            Comparator.comparingLong((Place portal) -> distanceSquared(portal, target))
                .thenComparingInt(Place::y));
  }

  static long distanceSquared(Place from, Place to) {
    final long x = (long) from.x() - to.x();
    final long y = (long) from.y() - to.y();
    final long z = (long) from.z() - to.z();
    return x * x + y * y + z * z;
  }
}
