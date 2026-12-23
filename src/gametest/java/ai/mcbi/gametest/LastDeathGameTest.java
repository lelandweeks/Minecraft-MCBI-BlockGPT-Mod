package ai.mcbi.gametest;

import java.util.List;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Items;

// Dies with an item, respawns, reads the line about it and asks where, which mcbi.ai answers with a
// world action. Then the item is gone, and the player dies again with one on the cursor.
public final class LastDeathGameTest implements FabricClientGameTest {
  // Chosen: twice the second the game keeps the death screen's buttons off.
  private static final int BUTTONS_ON_TICKS = 2 * 20;

  // Chosen: well inside the chunks the game runs around the respawned player, which it unloaded
  // while the player was dead.
  private static final int BLOCKS_FROM_SPAWN = 40;

  // An item lasts 5 minutes, and each death here is asked about within the first.
  private static final String ITEM_TIME = "(5 min 0|4 min \\d+) s";

  // Chosen: one second for the server's changes to take hold.
  private static final int SETTLE_TICKS = 20;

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
      // Far enough from the respawn that the player does not pick the item up again.
      player.moveTo(BLOCKS_FROM_SPAWN, BLOCKS_FROM_SPAWN);
      final BlockPos died = player.position();
      player.runAsServer("give @a minecraft:diamond 3");
      context.waitTicks(SETTLE_TICKS);
      player.type("/kill");
      respawn(context);
      final String place = PlayerText.position(died.getX(), died.getY(), died.getZ());
      final String overworld = PlayerText.of("mcbi.dimension.overworld");
      final Pattern itemsLeft = PlayerText.matching("mcbi.answers.items.disappearing", ITEM_TIME);
      final Pattern deathLine =
          Pattern.compile(
              PlayerText.matching(
                      "mcbi.answers.died.here",
                      Pattern.quote(place),
                      Pattern.quote(overworld),
                      "\\d+ blocks?")
                  + " "
                  + itemsLeft);
      player.waitForLineMatching(deathLine);
      player.takeScreenshot("death-line");

      final Pattern where =
          PlayerText.exactly(
              "mcbi.answers.death.place", place, overworld, PlayerText.of("mcbi.time.just_now"));
      final Pattern cause = PlayerText.exactly("mcbi.answers.death.cause", "generic kill");
      final Pattern asking = PlayerText.exactly("mcbi.ask.asking");
      player.type("/mcbi where did I last die");
      player.waitForChatMatching(List.of(asking, where, cause, itemsLeft));
      player.takeScreenshot("last-death");

      player.runAsServer("kill @e[type=minecraft:item]");
      context.waitTicks(SETTLE_TICKS);
      player.type("/mcbi where did I last die");
      player.waitForChatMatching(
          List.of(asking, where, cause, PlayerText.exactly("mcbi.answers.items.gone")));

      // The game drops an item on the cursor only once it removes the dead player.
      player.moveTo(BLOCKS_FROM_SPAWN, BLOCKS_FROM_SPAWN);
      player.holdOnCursor(Items.DIAMOND);
      player.runAsServer("kill @a");
      respawn(context);
      player.waitForLineMatching(deathLine);
      player.type("/mcbi where did I last die");
      player.waitForChatMatching(List.of(asking, where, cause, itemsLeft));
    }
  }

  private static void respawn(ClientGameTestContext context) {
    context.waitForScreen(DeathScreen.class);
    context.waitTicks(BUTTONS_ON_TICKS);
    context.clickScreenButton("deathScreen.respawn");
    context.waitForScreen(null);
    context.waitFor(client -> client.player.isAlive());
  }
}
