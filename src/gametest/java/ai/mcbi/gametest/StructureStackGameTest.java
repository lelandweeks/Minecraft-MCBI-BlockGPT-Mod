package ai.mcbi.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

// Stands in a village with the structure stack shown. The screenshot is the record, since the stack
// is only drawn.
public final class StructureStackGameTest implements FabricClientGameTest {
  @Override
  public void runTest(ClientGameTestContext context) {
    try (TestSingleplayerContext world = Village.worldBuilder(context).create()) {
      final var player = new TestPlayer(context, world.getServer());
      Village.find(world.getServer()).standIn(player);
      player.takeScreenshot("structure-stack");
    }
  }
}
