package ai.mcbi.gametest;

import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

// Pauses the world history and asks for it.
public final class MemoryOffGameTest implements FabricClientGameTest {
  private static final String WORLD_HISTORY = "mcbi.settings.journal";

  @Override
  public void runTest(ClientGameTestContext context) {
    try (TestSingleplayerContext world = context.worldBuilder().create()) {
      final var player = new TestPlayer(context, world.getServer());
      SettingsPage.change(context, player, WORLD_HISTORY, "mcbi.settings.on");
      player.type("/mcbi history");
      player.waitForChat(List.of(PlayerText.of("mcbi.journal.off")));
      player.takeScreenshot("memory-off");
      SettingsPage.change(context, player, WORLD_HISTORY, "mcbi.settings.paused");
    }
  }
}
