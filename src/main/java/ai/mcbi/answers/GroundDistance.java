package ai.mcbi.answers;

import ai.mcbi.journal.BlockBox;

public final class GroundDistance {
  private GroundDistance() {}

  // In blocks along the ground, ignoring height: 0 when x and z are inside the box's footprint.
  public static double measureToBox(BlockBox box, int x, int z) {
    final int xGap = Math.max(0, Math.max(box.minX() - x, x - box.maxX()));
    final int zGap = Math.max(0, Math.max(box.minZ() - z, z - box.maxZ()));
    return Math.hypot(xGap, zGap);
  }

  public static double measureBetween(int fromX, int fromZ, int toX, int toZ) {
    return Math.hypot(toX - fromX, toZ - fromZ);
  }

  public static ChatText describeBlocks(double distance) {
    final long rounded = Math.round(distance);
    return rounded == 1
        ? new ChatText.Translated("mcbi.answers.block")
        : new ChatText.Translated("mcbi.answers.blocks", new ChatText.Plain(rounded));
  }
}
