package ai.mcbi.pictures;

import ai.mcbi.journal.Place;

// The portal blocks of one nether portal, without its frame. The last block on each side is part of
// it.
public record PortalBox(
    String dimension, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
  // The player touches a portal from the block beside it.
  private static final int REACH = 1;

  // Whether a player at the place can be in this portal.
  public boolean touches(Place place) {
    return place.dimension().equals(dimension)
        && isWithin(place.x(), minX, maxX)
        && isWithin(place.y(), minY, maxY)
        && isWithin(place.z(), minZ, maxZ);
  }

  // The lowest block in the middle, where a player usually walks through.
  public Place middle() {
    return new Place(dimension, (minX + maxX) / 2, minY, (minZ + maxZ) / 2);
  }

  private static boolean isWithin(int value, int min, int max) {
    return value >= min - REACH && value <= max + REACH;
  }
}
