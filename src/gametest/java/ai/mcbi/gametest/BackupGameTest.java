package ai.mcbi.gametest;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.phys.Vec2;

// Uses a chest and an ender chest, then turns the backup to mcbi.ai on.
public final class BackupGameTest implements FabricClientGameTest {
  private static final String BACK_UP = "mcbi.settings.world_history";

  // Every type of line docs/journal-format.md says is never sent. "world" goes as the request's own
  // fields.
  private static final Set<String> NEVER_SENT =
      Set.of("container_seen", "container_gone", "container_placed", "container_filled", "world");

  private static final String ENDER_CHEST = "ender_chest_seen";
  private static final String SENT_ENDER_CHEST =
      "[{\"id\":\"minecraft:diamond_sword\",\"count\":1,"
          + "\"enchantments\":[{\"id\":\"minecraft:sharpness\",\"level\":5}]}]";

  // Chosen: the sync starts at once when it is allowed, so 5 s would show one that should not run.
  private static final int NOTHING_SENT_TICKS = 5 * 20;

  // WorldSync sends at most once a minute in one run of the game; half a minute is added for the
  // request.
  private static final int SEND_TIMEOUT_TICKS = 90 * 20;

  // Chosen: one second, as often as JournalRecorder looks at the containers around the player.
  private static final int CLICK_TICKS = 20;

  // The size of the game's screen for a chest of three rows, in GUI units.
  private static final int CHEST_SCREEN_WIDTH = 176;
  private static final int CHEST_SCREEN_HEIGHT = 168;
  // Half a slot, to click its middle.
  private static final int SLOT_CENTER = 8;

  @Override
  public void runTest(ClientGameTestContext context) {
    try (StubSite site = StubSite.start();
        TestSingleplayerContext world = context.worldBuilder().create()) {
      final var player = new TestPlayer(context, world.getServer());
      final var log = MemoryLog.in(world.getWorldSave().getSaveDirectory());
      useContainers(context, player);
      log.waitForTypes(context, NEVER_SENT);
      log.waitForTypes(context, Set.of(ENDER_CHEST));

      TestAccount.signIn(player);
      context.waitTicks(NOTHING_SENT_TICKS);
      if (!site.syncedLines().isEmpty()) {
        throw new AssertionError("With the backup off the stub got " + site.syncedLines());
      }

      SettingsPage.change(context, player, BACK_UP, "mcbi.settings.off");
      context.waitFor(client -> !site.syncedLines().isEmpty(), SEND_TIMEOUT_TICKS);
      final List<JsonObject> sent = site.syncedLines();
      final List<JsonObject> expected =
          log.lines().stream()
              .filter(line -> !NEVER_SENT.contains(MemoryLog.type(line)))
              .map(BackupGameTest::asSent)
              .limit(sent.size())
              .toList();
      if (!sent.equals(expected)) {
        throw new AssertionError("The stub got " + sent + " and not " + expected);
      }
      final List<String> enderChests =
          sent.stream()
              .filter(line -> MemoryLog.type(line).equals(ENDER_CHEST))
              .map(line -> line.get("items").toString())
              .toList();
      if (!enderChests.equals(List.of(SENT_ENDER_CHEST))) {
        throw new AssertionError("The stub got the ender chests " + enderChests);
      }
      SettingsPage.open(context, player);
      player.takeScreenshot("backup");
      context.clickScreenButton("gui.cancel");
      TestAccount.signOut(player);
    }
  }

  // An ender chest line's items are sent in the form its sent_items have.
  private static JsonObject asSent(JsonObject line) {
    if (MemoryLog.type(line).equals(ENDER_CHEST)) {
      line.add("items", line.remove("sent_items"));
    }
    return line;
  }

  // Places a chest and puts diamonds into it, looks into an ender chest and breaks the chest.
  private static void useContainers(ClientGameTestContext context, TestPlayer player) {
    final TestInput input = context.getInput();
    final BlockPos feet = player.position();
    final BlockPos chest = feet.east(2);
    final BlockPos enderChest = feet.west(2);
    player.runAsServer("give @a minecraft:chest");
    player.runAsServer(
        "item replace entity @a enderchest.0 with minecraft:diamond_sword["
            + "minecraft:custom_name=\"Steve Smith\",minecraft:enchantments={sharpness:5}]");
    player.runAsServer(
        "setblock %d %d %d minecraft:ender_chest"
            .formatted(enderChest.getX(), enderChest.getY(), enderChest.getZ()));
    context.waitTicks(CLICK_TICKS);

    player.use(chest.below());
    context.waitTicks(CLICK_TICKS);
    player.runAsServer("item replace entity @a weapon.mainhand with minecraft:diamond 3");
    context.waitTicks(CLICK_TICKS);

    player.use(chest);
    context.waitForScreen(ContainerScreen.class);
    putHeldItemIn(context);
    input.pressKey(InputConstants.KEY_ESCAPE);
    context.waitForScreen(null);

    player.use(enderChest);
    context.waitForScreen(ContainerScreen.class);
    context.waitTicks(CLICK_TICKS);
    input.pressKey(InputConstants.KEY_ESCAPE);
    context.waitForScreen(null);

    player.runAsServer(
        "setblock %d %d %d minecraft:air".formatted(chest.getX(), chest.getY(), chest.getZ()));
  }

  // Clicks the item the player holds, then the chest's first slot.
  private static void putHeldItemIn(ClientGameTestContext context) {
    final int held =
        context.computeOnClient(client ->
            client.player.containerMenu.slots.stream()
                .filter(Slot::hasItem)
                .findFirst()
                .orElseThrow()
                .index);
    clickSlot(context, held);
    clickSlot(context, 0);
  }

  private static void clickSlot(ClientGameTestContext context, int index) {
    final Vec2 cursor =
        context.computeOnClient(client -> {
          final Slot slot = client.player.containerMenu.slots.get(index);
          final Window window = client.getWindow();
          final int left = (window.getGuiScaledWidth() - CHEST_SCREEN_WIDTH) / 2;
          final int top = (window.getGuiScaledHeight() - CHEST_SCREEN_HEIGHT) / 2;
          return new Vec2(left + slot.x + SLOT_CENTER, top + slot.y + SLOT_CENTER)
              .scale((float) window.getScreenWidth() / window.getGuiScaledWidth());
        });
    context.getInput().setCursorPos(cursor.x, cursor.y);
    context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
    context.waitTicks(CLICK_TICKS);
  }
}
