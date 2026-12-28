package ai.mcbi.gametest;

import java.util.List;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

// Dies with an item, respawns, reads the line about it, sees its time count down and asks where,
// which mcbi.ai answers with a world action. Then the item is gone, and the player dies twice more:
// with one on the cursor, and far from there. Both timers pause while the player is away, and are
// back when the world is opened again. The item that is picked up takes its timer along.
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

  private static final String COMPASS = "minecraft:recovery_compass";
  private static final String TIME = "\\d:\\d\\d";
  private static final Pattern COUNTING = Pattern.compile(TIME);
  private static final Pattern NOT_LOADED = paused("mcbi.items_timer.not_loaded");
  private static final Pattern IN_THE_OVERWORLD =
      paused("mcbi.items_timer.elsewhere", PlayerText.of("mcbi.dimension.overworld"));

  // Chosen: longer than the second between two looks at the items.
  private static final int COUNTING_TICKS = 3 * 20;

  // Chosen: beyond the chunks the game runs around the player, and around the first two deaths.
  private static final int FAR_AWAY = 1000;

  // Chosen: a minute for a slow CI runner to make the Nether.
  private static final int TRIP_TIMEOUT_TICKS = 60 * 20;

  @Override
  public void runTest(ClientGameTestContext context) {
    final TestWorldSave save;
    try (StubSite site = StubSite.start();
        TestSingleplayerContext world =
            context
                .worldBuilder()
                .adjustSettings(settings -> settings.setAllowCommands(true))
                .create()) {
      save = world.getWorldSave();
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
      checkCountsDown(context);
      player.takeScreenshot("death-line");
      SettingsPage.change(context, player, "mcbi.settings.death_line", "mcbi.settings.on");
      DrawnStack.waitForNoLine(context, COMPASS);
      SettingsPage.change(context, player, "mcbi.settings.death_line", "mcbi.settings.off");
      DrawnStack.waitForLine(context, COMPASS, COUNTING);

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
      DrawnStack.waitForNoLine(context, COMPASS);

      // The game drops an item on the cursor only once it removes the dead player.
      player.moveTo(BLOCKS_FROM_SPAWN, BLOCKS_FROM_SPAWN);
      player.holdOnCursor(Items.DIAMOND);
      player.runAsServer("kill @a");
      respawn(context);
      player.waitForLineMatching(deathLine);
      player.type("/mcbi where did I last die");
      player.waitForChatMatching(List.of(asking, where, cause, itemsLeft));

      dieFarAway(context, player);
      goToTheNetherAndBack(context, player);
    }
    MemoryLog.in(save.getSaveDirectory()).waitForClosed(context);
    try (TestSingleplayerContext world = save.open()) {
      pickUp(context, new TestPlayer(context, world.getServer()));
    }
  }

  // The timer of the death before goes on, below the new one.
  private static void dieFarAway(ClientGameTestContext context, TestPlayer player) {
    player.moveTo(FAR_AWAY, FAR_AWAY);
    waitForTimers(context, List.of(NOT_LOADED));
    player.runAsServer("give @a minecraft:diamond");
    context.waitTicks(SETTLE_TICKS);
    player.runAsServer("kill @a");
    respawn(context);
    waitForTimers(context, List.of(NOT_LOADED, COUNTING));
    player.takeScreenshot("items-timers");
  }

  private static void goToTheNetherAndBack(ClientGameTestContext context, TestPlayer player) {
    // The player can land in lava there.
    player.runAsServer("gamemode creative @a");
    player.runAsServer("execute in minecraft:the_nether run tp @a 0 100 0");
    context.waitFor(
        client -> client.level != null && client.level.dimension() == Level.NETHER,
        TRIP_TIMEOUT_TICKS);
    waitForTimers(context, List.of(IN_THE_OVERWORLD, IN_THE_OVERWORLD));
    player.takeScreenshot("items-timers-elsewhere");
    player.runAsServer("execute in minecraft:overworld run tp @a 0 -60 0");
    context.waitFor(
        client -> client.level != null && client.level.dimension() == Level.OVERWORLD,
        TRIP_TIMEOUT_TICKS);
    waitForTimers(context, List.of(NOT_LOADED, COUNTING));
  }

  // The world was closed with both timers.
  private static void pickUp(ClientGameTestContext context, TestPlayer player) {
    player.waitForChunks();
    waitForTimers(context, List.of(NOT_LOADED, COUNTING));
    checkCountsDown(context);
    player.runAsServer("tp @e[type=minecraft:item] @p");
    context.waitFor(
        client -> client.player.getInventory().contains(new ItemStack(Items.DIAMOND)),
        TRIP_TIMEOUT_TICKS);
    waitForTimers(context, List.of(NOT_LOADED));
  }

  private static void waitForTimers(ClientGameTestContext context, List<Pattern> expected) {
    DrawnStack.waitForLines(context, COMPASS, expected);
  }

  private static void checkCountsDown(ClientGameTestContext context) {
    final String before = DrawnStack.waitForLine(context, COMPASS, COUNTING);
    context.waitTicks(COUNTING_TICKS);
    final String after = DrawnStack.waitForLine(context, COMPASS, COUNTING);
    // Both are one digit, a colon and two digits.
    if (after.compareTo(before) >= 0) {
      throw new AssertionError("The timer went from " + before + " to " + after);
    }
  }

  private static Pattern paused(String reasonKey, Object... values) {
    return Pattern.compile(
        PlayerText.matching("mcbi.items_timer.paused", TIME)
            + " "
            + PlayerText.exactly(reasonKey, values));
  }

  private static void respawn(ClientGameTestContext context) {
    context.waitForScreen(DeathScreen.class);
    context.waitTicks(BUTTONS_ON_TICKS);
    context.clickScreenButton("deathScreen.respawn");
    context.waitForScreen(null);
    context.waitFor(client -> client.player.isAlive());
  }
}
