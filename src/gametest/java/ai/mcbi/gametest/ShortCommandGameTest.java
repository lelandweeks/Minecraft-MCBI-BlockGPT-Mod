package ai.mcbi.gametest;

import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

// Asks the same question with /bi and /mcbi.
public final class ShortCommandGameTest implements FabricClientGameTest {
  private static final String QUESTION = "how do I find ancient debris";

  @Override
  public void runTest(ClientGameTestContext context) {
    try (StubSite site = StubSite.start();
        TestSingleplayerContext world = context.worldBuilder().create()) {
      final var player = new TestPlayer(context, world.getServer());
      final List<String> answer =
          List.of(
              PlayerText.of("mcbi.ask.asking"),
              StubAnswers.FIRST_PARAGRAPH,
              PlayerText.of("mcbi.ask.full_answer"),
              PlayerText.of("mcbi.ask.see_whole_answers"));
      player.type("/mcbi " + QUESTION);
      player.waitForChat(answer);
      player.type("/bi " + QUESTION);
      player.waitForChat(answer);
      player.takeScreenshot("short-command");
      final var asked = new StubQuestion(QUESTION, Optional.empty());
      if (!site.questions().equals(List.of(asked, asked))) {
        throw new AssertionError("The stub was asked " + site.questions());
      }
    }
  }
}
