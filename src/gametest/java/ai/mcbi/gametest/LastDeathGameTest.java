package ai.mcbi.gametest;

import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.core.BlockPos;

// Dies, respawns and asks where, which mcbi.ai answers with a world action.
public final class LastDeathGameTest implements FabricClientGameTest {
  // Chosen: twice the second the game keeps the death screen's buttons off.
  private static final int BUTTONS_ON_TICKS = 2 * 20;

  @Override
  public void runTest(ClientGameTestContext context) {
    try (StubSite site = StubSite.start();
        TestSingleplayerContext world =
            context
                .worldBuilder()
                .adjustSettings(settings -> settings.setAllowCommands(true))
                .create()) {
      final var player = new TestPlayer(context, world.getServer());
      site.answerWith(StubAnswers.LAST_DEATH);
      final BlockPos died = player.position();
      player.type("/kill");
      context.waitForScreen(DeathScreen.class);
      context.waitTicks(BUTTONS_ON_TICKS);
      context.clickScreenButton("deathScreen.respawn");
      context.waitForScreen(null);
      context.waitFor(client -> client.player.isAlive());
      player.type("/mcbi where did I last die");
      player.waitForChat(
          List.of(
              PlayerText.of("mcbi.ask.asking"),
              PlayerText.of(
                  "mcbi.answers.death.place",
                  PlayerText.position(died.getX(), died.getY(), died.getZ()),
                  PlayerText.of("mcbi.dimension.overworld"),
                  PlayerText.of("mcbi.time.just_now")),
              PlayerText.of("mcbi.answers.death.cause", "generic kill")));
      player.takeScreenshot("last-death");
    }
  }
}
