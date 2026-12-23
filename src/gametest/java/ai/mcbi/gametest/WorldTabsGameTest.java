package ai.mcbi.gametest;

import ai.mcbi.settings.ScreenTab;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

// Opens the Your world and Portals tabs from the title screen, then in a new world with world
// memory off, and turns it on from the tab. A setting changed meanwhile stays unsaved.
public final class WorldTabsGameTest implements FabricClientGameTest {
  // The size of the design's pictures.
  private static final int WINDOW_WIDTH = 960;
  private static final int WINDOW_HEIGHT = 540;

  private static final String REMEMBER = "mcbi.settings.remember_your_worlds";
  private static final String CORNER = "mcbi.settings.structure_stack_corner";
  private static final String LOWER_LEFT = "mcbi.settings.corner.lower_left";
  private static final String LOWER_RIGHT = "mcbi.settings.corner.lower_right";

  // The button goes through the corners in this order.
  private static final List<String> CORNERS_BACK_TO_LOWER_LEFT =
      List.of(LOWER_RIGHT, "mcbi.settings.corner.upper_left", "mcbi.settings.corner.upper_right");

  @Override
  public void runTest(ClientGameTestContext context) {
    final Pattern memoryOff =
        PlayerText.together(
            "mcbi.tab.memory_off.title", "mcbi.tab.memory_off", "mcbi.tab.memory_off.note");
    SettingsPage.resizeWindow(context, WINDOW_WIDTH, WINDOW_HEIGHT);
    final SettingsPage title = SettingsPage.openFromTitle(context);
    title.openTab(ScreenTab.PORTALS);
    title.waitForText(PlayerText.exactly("mcbi.tab.no_world"));
    title.openTab(ScreenTab.WORLD);
    title.waitForText(PlayerText.exactly("mcbi.tab.no_world"));
    context.takeScreenshot("tab-world-title");
    // The clicked tab has the keyboard's focus, and the arrow keys go through the tabs.
    context.getInput().pressKey(InputConstants.KEY_LEFT);
    title.waitForRow(REMEMBER, "mcbi.settings.on");
    title.press(REMEMBER, "mcbi.settings.on");
    title.doneToTitle();

    try (TestSingleplayerContext world = context.worldBuilder().create()) {
      final var player = new TestPlayer(context, world.getServer());
      player.waitForChunks();
      final SettingsPage off = SettingsPage.open(context, player);
      off.press(CORNER, LOWER_LEFT);
      off.openTab(ScreenTab.PORTALS);
      off.waitForText(memoryOff);
      off.openTab(ScreenTab.WORLD);
      off.waitForText(memoryOff);
      player.takeScreenshot("tab-memory-off");
      off.pressAlone("mcbi.tab.memory_off.turn_on");
      off.waitForText(PlayerText.matching("mcbi.world.about.one_session", ".+", ".+"));
      player.takeScreenshot("tab-world-new");

      // The changed corner is still unsaved, and Escape on another tab drops it.
      off.openTab(ScreenTab.SETTINGS);
      off.waitForRow(CORNER, LOWER_RIGHT);
      off.openTab(ScreenTab.PORTALS);
      off.waitForText(PlayerText.together("mcbi.portals.none.title", "mcbi.portals.none"));
      player.takeScreenshot("tab-portals-none");
      off.escape();
      final SettingsPage changed = SettingsPage.open(context, player);
      changed.waitForRow(REMEMBER, "mcbi.settings.on");

      // Done on another tab saves it.
      changed.press(CORNER, LOWER_LEFT);
      changed.openTab(ScreenTab.WORLD);
      changed.done();
      final SettingsPage saved = SettingsPage.open(context, player);
      CORNERS_BACK_TO_LOWER_LEFT.forEach(corner -> saved.press(CORNER, corner));
      saved.done();
    }
  }
}
