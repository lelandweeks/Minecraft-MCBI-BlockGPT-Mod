package ai.mcbi.gametest;

import ai.mcbi.journal.Place;
import ai.mcbi.settings.ScreenTab;
import java.util.List;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;

// Opens every tab in a world with the sample world's memory, in a wide window and the smallest, and
// stars a portal, whose row then stays at the top.
public final class SampleWorldTabsGameTest implements FabricClientGameTest {
  // The sizes of the design's pictures.
  private static final int WINDOW_WIDTH = 960;
  private static final int WINDOW_HEIGHT = 720;
  private static final int SMALL_WINDOW_WIDTH = 640;
  private static final int SMALL_WINDOW_HEIGHT = 480;

  private static final Pattern LINKS = Pattern.compile("\\d+ links\\..*");

  // Has a picture and no trip, so its row is the last. Far from every portal of the sample.
  private static final Place UNUSED_PORTAL = new Place("minecraft:overworld", -300, 70, 250);

  // Chosen: enough to reach rows below the first screen.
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
    log.addPicture(UNUSED_PORTAL);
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
      starLastRow(context, player);
    }
    log.waitForClosed(context);
    try (TestSingleplayerContext world = save.open()) {
      final var player = new TestPlayer(context, world.getServer());
      player.waitForChunks();
      final SettingsPage page = SettingsPage.open(context, player);
      page.openTab(ScreenTab.PORTALS);
      page.waitForText(LINKS);
      checkStarred(page.stars());
      page.done();
    }
  }

  private static void starLastRow(ClientGameTestContext context, TestPlayer player) {
    SettingsPage.resizeWindow(context, WINDOW_WIDTH, WINDOW_HEIGHT);
    final SettingsPage page = SettingsPage.open(context, player);
    page.openTab(ScreenTab.PORTALS);
    page.waitForText(LINKS);
    page.pressLastStar();
    page.waitForFirstStar(PlayerText.of("mcbi.portals.star.on"));
    checkStarred(page.stars());
    player.takeScreenshot("tab-portals-starred");
    page.done();
  }

  // Only the unused portal's row is starred, and it is the first.
  private static void checkStarred(List<String> stars) {
    final String position =
        PlayerText.position(UNUSED_PORTAL.x(), UNUSED_PORTAL.y(), UNUSED_PORTAL.z());
    if (!isOn(stars.getFirst())
        || !stars.getFirst().contains(position)
        || stars.stream().skip(1).anyMatch(SampleWorldTabsGameTest::isOn)) {
      throw new AssertionError("The rows are " + stars + ", without the starred one first");
    }
  }

  private static boolean isOn(String star) {
    return star.startsWith(
        PlayerText.of("options.on.composed", PlayerText.of("mcbi.portals.star_this")));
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
