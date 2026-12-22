package ai.mcbi.gametest;

import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

// Finds a village and lists it with /mcbi structures.
public final class StructuresGameTest implements FabricClientGameTest {
  @Override
  public void runTest(ClientGameTestContext context) {
    try (TestSingleplayerContext world = Village.worldBuilder(context).create()) {
      final var player = new TestPlayer(context, world.getServer());
      final Village village = Village.find(world.getServer());
      village.standIn(player);
      MemoryLog.in(world.getWorldSave().getSaveDirectory())
          .waitForTypes(context, Set.of("structure_seen"));
      village.standAway(player);
      player.type("/mcbi structures");
      player.waitForChat(
          List.of(
              PlayerText.of(
                  "mcbi.answers.structures.header", PlayerText.of("mcbi.dimension.overworld")),
              PlayerText.of(
                  "mcbi.answers.structures.kind",
                  "Village",
                  1,
                  village.position(),
                  Village.distance())));
      player.takeScreenshot("structures");
    }
  }
}
