package ai.mcbi.answers;

public final class GroundDistance {
  private GroundDistance() {}

  // As the game's /locate command measures: along the ground, in float, rounded down. /locate
  // squares in int, which overflows past about 46,000 blocks; this does not.
  public static long measureLikeLocate(int fromX, int fromZ, int toX, int toZ) {
    final long xGap = toX - fromX;
    final long zGap = toZ - fromZ;
    return (long) Math.floor((float) Math.sqrt((float) (xGap * xGap + zGap * zGap)));
  }

  public static double measureBetween(int fromX, int fromZ, int toX, int toZ) {
    return Math.hypot(toX - fromX, toZ - fromZ);
  }

  // "2,410 blocks".
  public static ChatText describeGroupedBlocks(double distance) {
    return new ChatText.Translated("mcbi.answers.blocks", ChatText.grouped(Math.round(distance)));
  }

  public static ChatText describeBlocks(double distance) {
    final long rounded = Math.round(distance);
    return rounded == 1
        ? new ChatText.Translated("mcbi.answers.block")
        : new ChatText.Translated("mcbi.answers.blocks", new ChatText.Plain(rounded));
  }
}
