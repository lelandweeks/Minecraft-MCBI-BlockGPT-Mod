package ai.mcbi.gametest;

import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

// Asks for the nearest village, which mcbi.ai answers with a world action.
public final class NearestStructureGameTest implements FabricClientGameTest {
  @Override
  public void runTest(ClientGameTestContext context) {
    try (StubSite site = StubSite.start();
        TestSingleplayerContext world = Village.worldBuilder(context).create()) {
      final var player = new TestPlayer(context, world.getServer());
      final Village village = Village.find(world.getServer());
      village.standIn(player);
      MemoryLog.in(world.getWorldSave().getSaveDirectory())
          .waitForTypes(context, Set.of("structure_seen"));
      village.standAway(player);
      site.answerWith(StubAnswers.NEAREST_VILLAGE);
      player.type("/mcbi where is the nearest village");
      player.waitForChat(
          List.of(
              PlayerText.of("mcbi.ask.asking"),
              PlayerText.of(
                  "mcbi.answers.nearest.found",
                  "Village",
                  village.position(),
                  Village.distance())));
      player.takeScreenshot("nearest-structure");
    }
  }
}
