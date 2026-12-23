package ai.mcbi.answers;

// Clockwise from north, which is toward negative z.
public enum Direction {
  NORTH("mcbi.direction.north"),
  NORTHEAST("mcbi.direction.northeast"),
  EAST("mcbi.direction.east"),
  SOUTHEAST("mcbi.direction.southeast"),
  SOUTH("mcbi.direction.south"),
  SOUTHWEST("mcbi.direction.southwest"),
  WEST("mcbi.direction.west"),
  NORTHWEST("mcbi.direction.northwest");

  private static final int DEGREES = 360 / values().length;

  private final String langKey;

  Direction(String langKey) {
    this.langKey = langKey;
  }

  // The direction of a point xGap blocks east and zGap blocks south of here. Not both are 0.
  static Direction of(int xGap, int zGap) {
    final double clockwiseFromNorth = Math.toDegrees(Math.atan2(xGap, -zGap));
    final int step = (int) Math.round(clockwiseFromNorth / DEGREES);
    return values()[Math.floorMod(step, values().length)];
  }

  public String langKey() {
    return langKey;
  }
}
