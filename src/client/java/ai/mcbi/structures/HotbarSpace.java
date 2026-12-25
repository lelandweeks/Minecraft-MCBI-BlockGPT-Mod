package ai.mcbi.structures;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.HumanoidArm;

// The room beside the hotbar at the bottom of the screen, in GUI units. Client thread only.
final class HotbarSpace {
  // The game's Hud draws the hotbar 182 wide in the middle, and the item in the other hand in a
  // slot that reaches 29 farther.
  private static final int HALF_HOTBAR = 91;
  private static final int OTHER_HAND_SLOT = 29;

  private HotbarSpace() {}

  static int width(Minecraft minecraft, LocalPlayer player, boolean isLeft) {
    final boolean isOtherHandLeft = player.getMainArm() == HumanoidArm.RIGHT;
    final boolean hasSlot = !player.getOffhandItem().isEmpty() && isOtherHandLeft == isLeft;
    return minecraft.getWindow().getGuiScaledWidth() / 2
        - HALF_HOTBAR
        - (hasSlot ? OTHER_HAND_SLOT : 0);
  }
}
