package ai.mcbi.gametest;

import ai.mcbi.journal.HistoryNumber;
import ai.mcbi.journal.WorldKey;
import ai.mcbi.port.ClientGameCalls;
import ai.mcbi.settings.ScreenTab;
import ai.mcbi.settings.SettingsScreen;
import java.nio.file.Files;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.core.BlockPos;

// On a dedicated server: finds a village and takes a portal's picture, then starts a new history.
// That one is empty but for what is around the player, the old one keeps its files, and the new one
// opens when the player joins again.
public final class NewHistoryGameTest implements FabricClientGameTest {
  // Chosen: added to the stub's port, and apart from ServerGameTest's.
  private static final int ABOVE_STUB_PORT = 200;

  // The width of the design's picture, and a height that shows every row without scrolling.
  private static final int WINDOW_WIDTH = 960;
  private static final int WINDOW_HEIGHT = 860;

  // In blocks. A portal's picture is taken from 3 to 12 blocks away.
  private static final int VIEW_DISTANCE = 4;

  // Chosen: as in PortalPicturesGameTest, a few more than the one the game takes.
  private static final int MOUSE_TICKS = 5;

  private static final String WORLD_HISTORY = "mcbi.settings.journal";
  private static final String CORNER = "mcbi.settings.structure_stack_corner";
  private static final String LOWER_LEFT = "mcbi.settings.corner.lower_left";
  private static final String LOWER_RIGHT = "mcbi.settings.corner.lower_right";
  private static final String NEW_HISTORY = "mcbi.settings.new_history";
  private static final String START_NEW = "mcbi.settings.new_history.start";

  private static final String LOCATED = "structure_located";

  @Override
  public void runTest(ClientGameTestContext context) {
    try (StubSite site = StubSite.start();
        TestDedicatedServerContext server =
            Village.worldBuilder(context).createServer(properties())) {
      final Histories histories;
      final String oldLog;
      // Only AutoCloseable is common to what connect returns on every release line.
      try (AutoCloseable connection = server.connect()) {
        final var player = new TestPlayer(context, server);
        player.waitForChunks();
        histories = Histories.ofServer(context);
        SettingsPage.resizeWindow(context, WINDOW_WIDTH, WINDOW_HEIGHT);
        final BlockPos portal = fillOldHistory(context, player, histories.old());
        checkNoRowWhilePaused(context, player);
        oldLog = startNewHistory(context, player, histories);
        checkIsEmpty(context, player, histories);
        checkHasNoPortals(context, player);
        // The game turns the player a tick after the mouse was moved to a tab.
        context.waitTicks(MOUSE_TICKS);
        // The portal has no picture in the new history.
        PortalPicturesGameTest.lookAt(context, portal.above());
        PortalPicturesGameTest.waitForPictures(context, histories.started().folder(), 1);
      }
      histories.started().waitForClosed(context);
      try (AutoCloseable connection = server.connect()) {
        final var player = new TestPlayer(context, server);
        player.waitForChunks();
        checkIsEmpty(context, player, histories);
        checkRowSignedIn(context, player);
      }
      histories.checkOldIs(oldLog);
      PortalPicturesGameTest.waitForPictures(context, histories.old().folder(), 1);
    } catch (Exception exception) {
      throw new IllegalStateException("The new history test failed", exception);
    }
  }

  private static Properties properties() {
    final var properties = new Properties();
    properties.setProperty("server-port", Integer.toString(StubSite.port() + ABOVE_STUB_PORT));
    return properties;
  }

  // Returns the portal's block. The player is left looking away from it.
  private static BlockPos fillOldHistory(
      ClientGameTestContext context, TestPlayer player, MemoryLog old) {
    player.runAsServer("op @a");
    player.type("/locate structure minecraft:village_plains");
    old.waitForTypes(context, Set.of(LOCATED));
    final BlockPos portal = player.position().north(VIEW_DISTANCE);
    PortalPicturesGameTest.buildPortal(player, portal);
    PortalPicturesGameTest.lookAt(context, portal.above());
    PortalPicturesGameTest.waitForPictures(context, old.folder(), 1);
    PortalPicturesGameTest.lookAt(context, player.position().south());
    return portal;
  }

  private static void checkNoRowWhilePaused(ClientGameTestContext context, TestPlayer player) {
    SettingsPage.change(context, player, WORLD_HISTORY, "mcbi.settings.on");
    final SettingsPage paused = SettingsPage.open(context, player);
    paused.waitForRows(signedOutRows("mcbi.settings.paused", List.of()));
    paused.press(WORLD_HISTORY, "mcbi.settings.paused");
    paused.done();
  }

  // Returns the old history's log once it is closed.
  private static String startNewHistory(
      ClientGameTestContext context, TestPlayer player, Histories histories) {
    final SettingsPage page = SettingsPage.open(context, player);
    page.waitForRows(
        signedOutRows("mcbi.settings.on", List.of(SettingsPage.row(NEW_HISTORY, START_NEW))));
    page.press(CORNER, LOWER_LEFT);

    page.press(NEW_HISTORY, START_NEW);
    context.waitForScreen(ConfirmScreen.class);
    hideToasts(context);
    player.takeScreenshot("new-history-confirm");
    context.clickScreenButton("gui.no");
    context.waitForScreen(SettingsScreen.class);
    if (Files.exists(histories.started().folder())) {
      throw new AssertionError("A new history was started without the player's yes");
    }

    page.press(NEW_HISTORY, START_NEW);
    context.waitForScreen(ConfirmScreen.class);
    context.clickScreenButton("gui.yes");
    context.waitForScreen(SettingsScreen.class);
    // The player has not moved, so these are the chunks that were loaded already.
    histories.started().waitForTypes(context, Set.of("session_start", "chunk_loaded"));
    // The changed corner is still there, and still unsaved.
    page.waitForRow(NEW_HISTORY, START_NEW);
    page.waitForRow(CORNER, LOWER_RIGHT);
    page.cancel();

    histories.old().waitForClosed(context);
    return histories.old().text();
  }

  private static void checkIsEmpty(
      ClientGameTestContext context, TestPlayer player, Histories histories) {
    player.type("/mcbi structures");
    player.waitForChat(List.of(PlayerText.of("mcbi.answers.structures.none_on_server")));
    final SettingsPage page = SettingsPage.open(context, player);
    page.openTab(ScreenTab.WORLD);
    page.waitForText(
        PlayerText.matching(
            "mcbi.world.about", Pattern.quote(histories.serverName() + " (2)"), ".+"));
    player.takeScreenshot("new-history-world");
    page.done();
    if (histories.started().lines().stream()
        .anyMatch(line -> MemoryLog.type(line).equals(LOCATED))) {
      throw new AssertionError("The new history holds the village found before it");
    }
  }

  private static void checkHasNoPortals(ClientGameTestContext context, TestPlayer player) {
    final SettingsPage page = SettingsPage.open(context, player);
    page.openTab(ScreenTab.PORTALS);
    page.waitForText(PlayerText.together("mcbi.portals.none.title", "mcbi.portals.none"));
    page.done();
  }

  private static void checkRowSignedIn(ClientGameTestContext context, TestPlayer player) {
    TestAccount.signIn(player);
    final SettingsPage page = SettingsPage.open(context, player);
    page.waitForRows(
        rows(
            "mcbi.settings.on",
            List.of(
                SettingsPage.row("mcbi.settings.world_history", "mcbi.settings.off"),
                SettingsPage.row(NEW_HISTORY, START_NEW),
                SettingsPage.row(
                    "mcbi.settings.stored_world", "mcbi.settings.stored_world.delete")),
            "mcbi.settings.mcbi_account.signout"));
    hideToasts(context);
    player.takeScreenshot("new-history-row");
    page.cancel();
    TestAccount.signOut(player);
  }

  // The game's own about chat messages on a server covers a corner of the screen.
  private static void hideToasts(ClientGameTestContext context) {
    context.runOnClient(client -> ClientGameCalls.toasts().clear());
  }

  private static List<String> signedOutRows(String worldHistoryKey, List<String> historyRows) {
    return rows(worldHistoryKey, historyRows, "mcbi.settings.mcbi_account.signin");
  }

  // historyRows are the last ones of the History section.
  private static List<String> rows(
      String worldHistoryKey, List<String> historyRows, String accountKey) {
    return Stream.of(
            List.of(
                SettingsPage.row(WORLD_HISTORY, worldHistoryKey),
                SettingsPage.row("mcbi.settings.death_line", "mcbi.settings.on")),
            historyRows,
            List.of(
                SettingsPage.row("mcbi.settings.structure_stack_shown", "mcbi.settings.shown"),
                SettingsPage.row(
                    SettingsPage.STRUCTURE_STACK_SHOWN_ON_SERVERS, "mcbi.settings.off"),
                SettingsPage.row(CORNER, LOWER_LEFT),
                SettingsPage.row("mcbi.settings.keys", "mcbi.settings.keys.button"),
                SettingsPage.row("mcbi.settings.mcbi_account", accountKey)))
        .flatMap(List::stream)
        .toList();
  }

  // The first two histories of the server the player is on.
  private record Histories(String serverName, MemoryLog old, MemoryLog started) {
    static Histories ofServer(ClientGameTestContext context) {
      final String address = context.computeOnClient(client -> client.getCurrentServer().ip);
      return new Histories(
          context.computeOnClient(client -> client.getCurrentServer().name),
          log(address, HistoryNumber.FIRST),
          log(address, HistoryNumber.FIRST + 1));
    }

    private static MemoryLog log(String address, int number) {
      return new MemoryLog(
          FabricLoader.getInstance()
              .getGameDir()
              .resolve("mcbi")
              .resolve("journal")
              .resolve(WorldKey.forServer(address, number).folderName()));
    }

    void checkOldIs(String expected) {
      if (!old.text().equals(expected)
          || old.lines().stream().noneMatch(line -> MemoryLog.type(line).equals(LOCATED))) {
        throw new AssertionError("The old history changed after the new one started");
      }
    }
  }
}
