package ai.mcbi.gametest;

import ai.mcbi.account.AccountFile;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;

// Signs out and asks a question.
public final class SignOutGameTest implements FabricClientGameTest {
  @Override
  public void runTest(ClientGameTestContext context) {
    try (StubSite site = StubSite.start();
        TestSingleplayerContext world = context.worldBuilder().create()) {
      final var player = new TestPlayer(context, world.getServer());
      TestAccount.signIn(player);
      player.type("/mcbi signed in");
      player.waitForChat(
          List.of(
              PlayerText.of("mcbi.ask.asking"),
              StubAnswers.FIRST_PARAGRAPH,
              StubAnswers.SECOND_PARAGRAPH,
              StubAnswers.THIRD_PARAGRAPH));

      TestAccount.signOut(player);
      final Path file = FabricLoader.getInstance().getConfigDir().resolve(AccountFile.NAME);
      if (AccountFile.read(file).credentials().isPresent()) {
        throw new AssertionError(file + " still holds the token");
      }
      player.type("/mcbi signed out");
      player.waitForChat(
          List.of(
              PlayerText.of("mcbi.ask.asking"),
              StubAnswers.FIRST_PARAGRAPH,
              PlayerText.of("mcbi.ask.full_answer"),
              PlayerText.of("mcbi.ask.see_whole_answers")));
      player.takeScreenshot("sign-out");

      final String bearer = "Bearer " + StubSite.TOKEN;
      final List<StubQuestion> expected =
          List.of(
              new StubQuestion("signed in", Optional.of(bearer)),
              new StubQuestion("signed out", Optional.empty()));
      if (!site.questions().equals(expected)) {
        throw new AssertionError("The stub was asked " + site.questions());
      }
      context.waitFor(client -> site.unlinkedTokens().equals(List.of(bearer)));
    }
  }
}
