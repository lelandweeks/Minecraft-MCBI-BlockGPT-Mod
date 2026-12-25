package ai.mcbi.pictures;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

// How the player sees a portal close by.
final class PortalView {
  // The requirement's, in blocks from the eyes to the portal's middle.
  static final int FARTHEST = 12;
  private static final int NEAREST = 3;

  // Chosen: a portal with its middle in the middle half of the picture is not cut off at the edge.
  private static final double MIDDLE_HALF = 0.5;

  // Chosen: the lowest part of a portal, which the player walks through. A tall one has its middle
  // above the screen.
  private static final int LOOKED_AT_HEIGHT = 5;

  private PortalView() {}

  static double distance(LocalPlayer player, PortalBox portal) {
    return player.getEyePosition().distanceTo(middle(portal));
  }

  // For a portal within FARTHEST and the first-person camera only. Client thread only.
  static PortalSight sight(Minecraft minecraft, LocalPlayer player, PortalBox portal) {
    if (distance(player, portal) < NEAREST) {
      return PortalSight.TOO_CLOSE;
    }
    final Vec3 eyes = player.getEyePosition();
    final Vec3 middle = middle(portal);
    return isInMiddle(minecraft, player, middle.subtract(eyes)) && !isHidden(player, eyes, middle)
        ? PortalSight.LOOKED_AT
        : PortalSight.NOT_LOOKED_AT;
  }

  private static boolean isInMiddle(Minecraft minecraft, LocalPlayer player, Vec3 toPortal) {
    final Vec3 ahead = player.getViewVector(1);
    final Vec3 up = player.getUpVector(1);
    final double depth = toPortal.dot(ahead);
    if (depth <= 0) {
      return false;
    }
    final Window window = minecraft.getWindow();
    final PictureSize.Crop picture = PictureSize.crop(window.getWidth(), window.getHeight());
    // The game's field of view setting is the height of the window.
    final double blocksPerPixel =
        2
            * depth
            * Math.tan(Math.toRadians(minecraft.options.fov().get()) / 2)
            / window.getHeight();
    final double halfHeight = blocksPerPixel * picture.height() / 2;
    final double halfWidth = blocksPerPixel * picture.width() / 2;
    return Math.abs(toPortal.dot(up)) <= halfHeight * MIDDLE_HALF
        && Math.abs(toPortal.dot(ahead.cross(up))) <= halfWidth * MIDDLE_HALF;
  }

  // Portal blocks do not stop the ray.
  private static boolean isHidden(LocalPlayer player, Vec3 eyes, Vec3 middle) {
    return player
            .level()
            .clip(
                new ClipContext(
                    eyes, middle, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player))
            .getType()
        != HitResult.Type.MISS;
  }

  private static Vec3 middle(PortalBox portal) {
    return new Vec3(
        (portal.minX() + portal.maxX() + 1) / 2.0,
        (portal.minY() + Math.min(portal.maxY() + 1, portal.minY() + LOOKED_AT_HEIGHT)) / 2.0,
        (portal.minZ() + portal.maxZ() + 1) / 2.0);
  }
}
