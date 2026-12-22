package ai.mcbi.gametest;

import java.net.URI;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

// Asks a question with a long answer without signing in.
public final class FirstParagraphGameTest implements FabricClientGameTest {
  @Override
  public void runTest(ClientGameTestContext context) {
    try (StubSite site = StubSite.start();
        TestSingleplayerContext world = context.worldBuilder().create()) {
      final var player = new TestPlayer(context, world.getServer());
      player.type("/mcbi how do I find ancient debris");
      player.waitForChat(
          List.of(
              PlayerText.of("mcbi.ask.asking"),
              StubAnswers.FIRST_PARAGRAPH,
              PlayerText.of("mcbi.ask.full_answer"),
              PlayerText.of("mcbi.ask.see_whole_answers")));
      final URI link = player.linkIn(PlayerText.of("mcbi.ask.full_answer"));
      if (!link.equals(site.answerUri())) {
        throw new AssertionError("The answer link opens " + link);
      }
      player.takeScreenshot("first-paragraph");
    }
  }
}
