package ai.mcbi.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.core.BlockPos;

// Opens a librarian's trades, asks who sells Mending, and asks again once the librarian is dead.
public final class VillagerTradesGameTest implements FabricClientGameTest {
  // Without AI it stays where it is, and with experience it keeps its profession.
  private static final String LIBRARIAN =
      "summon minecraft:villager %s %d %s {NoAI:1b,Xp:1,VillagerData:{level:1,"
          + "profession:\"minecraft:librarian\",type:\"minecraft:plains\"},Offers:{Recipes:[{"
          + "buy:{id:\"minecraft:emerald\",count:12},buyB:{id:\"minecraft:book\",count:1},"
          + "sell:{id:\"minecraft:enchanted_book\",count:1,components:{"
          + "\"minecraft:stored_enchantments\":{\"minecraft:mending\":1}}},maxUses:12,uses:0}]}}";

  private static final int BLOCKS_AWAY = 2;

  // The middle of a block.
  private static final double BLOCK_CENTER = 0.5;

  // Chosen: one second for the server's changes to reach the client.
  private static final int SETTLE_TICKS = 20;

  @Override
  public void runTest(ClientGameTestContext context) {
    try (StubSite site = StubSite.start();
        TestSingleplayerContext world = context.worldBuilder().create()) {
      final var player = new TestPlayer(context, world.getServer());
      final var log = MemoryLog.in(world.getWorldSave().getSaveDirectory());
      final BlockPos librarian = player.position().west(BLOCKS_AWAY);
      player.runAsServer(
          LIBRARIAN.formatted(
              librarian.getX() + BLOCK_CENTER, librarian.getY(), librarian.getZ() + BLOCK_CENTER));
      context.waitTicks(SETTLE_TICKS);
      player.use(librarian.above());
      context.waitForScreen(MerchantScreen.class);
      context.waitTicks(SETTLE_TICKS);
      context.getInput().pressKey(InputConstants.KEY_ESCAPE);
      context.waitForScreen(null);

      site.answerWith(
          StubAnswers.worldAction("find_trade", "{\"enchantment\":\"minecraft:mending\"}"));
      player.type("/mcbi who sells mending");
      final String mending = PlayerText.of("enchantment.minecraft.mending");
      player.waitForChat(
          List.of(
              PlayerText.of("mcbi.ask.asking"),
              PlayerText.of(
                  "mcbi.answers.trades.villager",
                  PlayerText.of(
                      "mcbi.answers.trades.enchantment",
                      mending,
                      PlayerText.of("enchantment.level.1")),
                  PlayerText.of("entity.minecraft.villager.librarian"),
                  PlayerText.position(librarian.getX(), librarian.getY(), librarian.getZ()),
                  PlayerText.of("mcbi.answers.blocks", BLOCKS_AWAY),
                  PlayerText.of(
                      "mcbi.answers.list_last",
                      PlayerText.of("mcbi.answers.trades.emeralds", 12),
                      PlayerText.of("mcbi.answers.trades.book")),
                  PlayerText.of("mcbi.time.just_now"))));
      player.takeScreenshot("trades");

      player.runAsServer("kill @e[type=minecraft:villager]");
      log.waitForTypes(context, Set.of("villager_gone"));
      player.type("/mcbi who sells mending");
      player.waitForChat(
          List.of(
              PlayerText.of("mcbi.ask.asking"),
              PlayerText.of("mcbi.answers.trades.none_sells", mending, mending)));
    }
  }
}
