package ai.mcbi.gametest;

import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

// Stands in a village and checks that the structure stack draws its line and no other.
public final class StructureStackGameTest implements FabricClientGameTest {
  private static final List<DrawnStack.Line> VILLAGE =
      List.of(new DrawnStack.Line("Village", "minecraft:bell"));

  // Chosen: ten of the stack's once-a-second scans, for a slow CI runner.
  private static final int STACK_TIMEOUT_TICKS = 10 * 20;

  @Override
  public void runTest(ClientGameTestContext context) {
    try (TestSingleplayerContext world = Village.worldBuilder(context).create()) {
      final var player = new TestPlayer(context, world.getServer());
      Village.find(world.getServer()).standIn(player);
      waitForStack(context);
      player.takeScreenshot("structure-stack");
    }
  }

  private static void waitForStack(ClientGameTestContext context) {
    try {
      context.waitFor(client -> DrawnStack.lines().equals(VILLAGE), STACK_TIMEOUT_TICKS);
    } catch (AssertionError error) {
      final List<DrawnStack.Line> drawn = context.computeOnClient(client -> DrawnStack.lines());
      throw new AssertionError("The stack draws " + drawn + " and not " + VILLAGE, error);
    }
  }
}
