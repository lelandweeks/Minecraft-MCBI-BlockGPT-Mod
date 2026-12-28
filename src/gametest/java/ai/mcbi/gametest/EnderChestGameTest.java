package ai.mcbi.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.BlockPos;

// Asks a question before and after looking into an ender chest, and with the world history
// paused.
public final class EnderChestGameTest implements FabricClientGameTest {
  private static final String WORLD_HISTORY = "mcbi.settings.journal";

  // Chosen: one second for the server's changes to reach the client.
  private static final int SETTLE_TICKS = 20;

  @Override
  public void runTest(ClientGameTestContext context) {
    try (StubSite site = StubSite.start();
        TestSingleplayerContext world = context.worldBuilder().create()) {
      final var player = new TestPlayer(context, world.getServer());
      checkSent(ask(player, site), "null");

      lookIntoEnderChest(context, player);
      final JsonObject enderChest = ask(player, site).getAsJsonObject();
      checkSent(
          enderChest.get("items"),
          "[{\"id\":\"minecraft:diamond\",\"count\":23},"
              + "{\"id\":\"minecraft:potion\",\"count\":1,"
              + "\"potion\":\"minecraft:strong_healing\"}]");

      SettingsPage.change(context, player, WORLD_HISTORY, "mcbi.settings.on");
      checkSent(ask(player, site), "null");
      SettingsPage.change(context, player, WORLD_HISTORY, "mcbi.settings.paused");
    }
  }

  // What the question sent about the ender chest.
  private static JsonElement ask(TestPlayer player, StubSite site) {
    player.type("/mcbi how many diamonds are in my ender chest");
    player.waitForChat(
        List.of(
            PlayerText.of("mcbi.ask.asking"),
            StubAnswers.FIRST_PARAGRAPH,
            PlayerText.of("mcbi.ask.full_answer"),
            PlayerText.of("mcbi.ask.see_whole_answers")));
    return site.questionContexts().getLast().get("ender_chest");
  }

  private static void lookIntoEnderChest(ClientGameTestContext context, TestPlayer player) {
    final BlockPos enderChest = player.position().west(2);
    player.runAsServer("item replace entity @a enderchest.0 with minecraft:diamond 23");
    player.runAsServer(
        "item replace entity @a enderchest.5 with"
            + " minecraft:potion[minecraft:potion_contents={potion:\"minecraft:strong_healing\"}]");
    player.runAsServer(
        "setblock %d %d %d minecraft:ender_chest"
            .formatted(enderChest.getX(), enderChest.getY(), enderChest.getZ()));
    context.waitTicks(SETTLE_TICKS);
    player.use(enderChest);
    context.waitForScreen(ContainerScreen.class);
    context.waitTicks(SETTLE_TICKS);
    context.getInput().pressKey(InputConstants.KEY_ESCAPE);
    context.waitForScreen(null);
  }

  private static void checkSent(JsonElement sent, String expected) {
    if (!sent.toString().equals(expected)) {
      throw new AssertionError("The question sent " + sent + " and not " + expected);
    }
  }
}
