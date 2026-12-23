package ai.mcbi.gametest;

import ai.mcbi.settings.ScreenTab;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;

// Opens every tab in a world with the sample world's memory, in a wide window and the smallest.
public final class SampleWorldTabsGameTest implements FabricClientGameTest {
  // The sizes of the design's pictures.
  private static final int WINDOW_WIDTH = 960;
  private static final int WINDOW_HEIGHT = 720;
  private static final int SMALL_WINDOW_WIDTH = 640;
  private static final int SMALL_WINDOW_HEIGHT = 480;

  private static final Pattern LINKS = Pattern.compile("\\d+ links\\..*");

  // Chosen: enough to reach links that go both ways, which come after the others.
  private static final int KEY_PRESSES = 12;

  @Override
  public void runTest(ClientGameTestContext context) {
    final TestWorldSave save;
    try (TestSingleplayerContext world = context.worldBuilder().create()) {
      save = world.getWorldSave();
      new TestPlayer(context, world.getServer()).waitForChunks();
    }
    final var log = MemoryLog.in(save.getSaveDirectory());
    log.waitForClosed(context);
    log.replaceWithSample();
    try (TestSingleplayerContext world = save.open()) {
      final var player = new TestPlayer(context, world.getServer());
      player.waitForChunks();
      SettingsPage.resizeWindow(context, WINDOW_WIDTH, WINDOW_HEIGHT);
      takeScreenshots(context, player, "sample");
      SettingsPage.resizeWindow(context, SMALL_WINDOW_WIDTH, SMALL_WINDOW_HEIGHT);
      takeScreenshots(context, player, "small");
      final SettingsPage page = SettingsPage.open(context, player);
      page.openTab(ScreenTab.PORTALS);
      page.waitForText(LINKS);
      page.scrollWithKeys(KEY_PRESSES);
      player.takeScreenshot("tab-portals-small-scrolled");
      page.done();
    }
  }

  private static void takeScreenshots(
      ClientGameTestContext context, TestPlayer player, String size) {
    final Pattern about =
        PlayerText.matching("mcbi.world.about.sessions", ".+", ".+", "\\d+", ".+", ".+");
    final SettingsPage page = SettingsPage.open(context, player);
    player.takeScreenshot("tab-settings-" + size);
    page.openTab(ScreenTab.WORLD);
    page.waitForText(about);
    player.takeScreenshot("tab-world-" + size);
    page.openTab(ScreenTab.PORTALS);
    page.waitForText(LINKS);
    player.takeScreenshot("tab-portals-" + size);
    page.done();
  }
}
