package ai.mcbi.gametest;

import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

// Stands in a village and checks that the structure stack draws its line and no other, and that
// estimating on servers changes nothing in single-player.
public final class StructureStackGameTest implements FabricClientGameTest {
  private static final List<DrawnStack.Line> VILLAGE =
      List.of(new DrawnStack.Line("Village", "minecraft:bell"));

  // Chosen: past the 5 s after which estimates show on a server.
  private static final int ESTIMATE_WAIT_TICKS = 7 * 20;

  @Override
  public void runTest(ClientGameTestContext context) {
    try (TestSingleplayerContext world = Village.worldBuilder(context).create()) {
      final var player = new TestPlayer(context, world.getServer());
      Village.find(world.getServer()).standIn(player);
      DrawnStack.waitFor(context, VILLAGE);
      player.takeScreenshot("structure-stack");
      SettingsPage.change(
          context, player, SettingsPage.STRUCTURE_STACK_SHOWN_ON_SERVERS, "mcbi.settings.off");
      context.waitTicks(ESTIMATE_WAIT_TICKS);
      DrawnStack.waitFor(context, VILLAGE);
      SettingsPage.change(
          context, player, SettingsPage.STRUCTURE_STACK_SHOWN_ON_SERVERS, "mcbi.settings.on");
    }
  }
}
