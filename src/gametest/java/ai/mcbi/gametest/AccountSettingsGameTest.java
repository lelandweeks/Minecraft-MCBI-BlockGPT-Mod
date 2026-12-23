package ai.mcbi.gametest;

import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

// Opens the settings signed out and signed in.
public final class AccountSettingsGameTest implements FabricClientGameTest {
  // Fabric's own width and twice its height, so a screenshot shows every row without scrolling.
  private static final int WINDOW_WIDTH = 854;
  private static final int WINDOW_HEIGHT = 960;

  @Override
  public void runTest(ClientGameTestContext context) {
    try (StubSite site = StubSite.start();
        TestSingleplayerContext world = context.worldBuilder().create()) {
      final var player = new TestPlayer(context, world.getServer());
      context.getInput().resizeWindow(WINDOW_WIDTH, WINDOW_HEIGHT);
      final String remember =
          SettingsPage.row("mcbi.settings.remember_your_worlds", "mcbi.settings.on");
      final String deathLine = SettingsPage.row("mcbi.settings.death_line", "mcbi.settings.on");
      final String shown =
          SettingsPage.row("mcbi.settings.structure_stack_shown", "mcbi.settings.shown");
      final String corner =
          SettingsPage.row(
              "mcbi.settings.structure_stack_corner", "mcbi.settings.corner.lower_left");
      final String keys = SettingsPage.row("mcbi.settings.keys", "mcbi.settings.keys.button");

      final SettingsPage signedOut = SettingsPage.open(context, player);
      signedOut.waitForRows(
          List.of(
              remember,
              deathLine,
              shown,
              corner,
              keys,
              SettingsPage.row("mcbi.settings.mcbi_account", "mcbi.settings.mcbi_account.signin")));
      player.takeScreenshot("account-settings-signed-out");
      signedOut.cancel();

      TestAccount.signIn(player);
      final SettingsPage signedIn = SettingsPage.open(context, player);
      signedIn.waitForRows(
          List.of(
              remember,
              deathLine,
              SettingsPage.row("mcbi.settings.world_history", "mcbi.settings.off"),
              SettingsPage.row("mcbi.settings.stored_world", "mcbi.settings.stored_world.delete"),
              shown,
              corner,
              keys,
              SettingsPage.row(
                  "mcbi.settings.mcbi_account", "mcbi.settings.mcbi_account.signout")));
      player.takeScreenshot("account-settings-signed-in");
      signedIn.cancel();
      TestAccount.signOut(player);
    }
  }
}
