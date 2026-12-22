package ai.mcbi.gametest;

import java.net.URI;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

// Signs in with /mcbi signin.
public final class SignInGameTest implements FabricClientGameTest {
  @Override
  public void runTest(ClientGameTestContext context) {
    try (StubSite site = StubSite.start();
        TestSingleplayerContext world = context.worldBuilder().create()) {
      final var player = new TestPlayer(context, world.getServer());
      TestAccount.signIn(player);
      final URI link = player.linkIn(PlayerText.of("mcbi.account.signin.link"));
      if (!link.equals(site.approvalUri())) {
        throw new AssertionError("The sign-in link opens " + link);
      }
      player.takeScreenshot("sign-in");
      TestAccount.signOut(player);
    }
  }
}
