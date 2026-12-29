package ai.mcbi.gametest;

import ai.mcbi.account.AccountFile;
import java.net.URI;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;

// Signs in with /mcbi signin and looks for the token in the game folder.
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
      checkTokenIsOnlyInTheAccountFile();
      TestAccount.signOut(player);
    }
  }

  private static void checkTokenIsOnlyInTheAccountFile() {
    final Path file = TestAccount.file();
    if (AccountFile.read(file).credentials().isEmpty()) {
      throw new AssertionError(file + " does not hold the token");
    }
    final List<Path> holders =
        FilesHolding.text(FabricLoader.getInstance().getGameDir(), StubSite.TOKEN);
    if (!holders.isEmpty()) {
      throw new AssertionError("The token is in " + holders);
    }
  }
}
