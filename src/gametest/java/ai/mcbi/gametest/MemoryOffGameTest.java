package ai.mcbi.gametest;

import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

// Turns "Remember your worlds" off and asks for the world memory.
public final class MemoryOffGameTest implements FabricClientGameTest {
  private static final String REMEMBER = "mcbi.settings.remember_your_worlds";

  @Override
  public void runTest(ClientGameTestContext context) {
    try (TestSingleplayerContext world = context.worldBuilder().create()) {
      final var player = new TestPlayer(context, world.getServer());
      SettingsPage.change(context, player, REMEMBER, "mcbi.settings.on");
      player.type("/mcbi memory");
      player.waitForChat(List.of(PlayerText.of("mcbi.journal.off")));
      player.takeScreenshot("memory-off");
      SettingsPage.change(context, player, REMEMBER, "mcbi.settings.off");
    }
  }
}
