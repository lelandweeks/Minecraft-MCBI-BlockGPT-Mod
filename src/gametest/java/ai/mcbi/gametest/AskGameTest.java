package ai.mcbi.gametest;

import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

// Asks one question with /mcbi. A crash or a mixin error fails the run.
public final class AskGameTest implements FabricClientGameTest {
  private static final String QUESTION = "how do I find ancient debris";

  @Override
  public void runTest(ClientGameTestContext context) {
    try (StubSite site = StubSite.start();
        TestSingleplayerContext world = context.worldBuilder().create()) {
      final var player = new TestPlayer(context, world.getServer());
      player.type("/mcbi " + QUESTION);
      player.waitForChat(
          List.of(
              PlayerText.of("mcbi.ask.asking"),
              StubAnswers.FIRST_PARAGRAPH,
              PlayerText.of("mcbi.ask.full_answer"),
              PlayerText.of("mcbi.ask.see_whole_answers")));
      player.takeScreenshot("ask");
      final var asked = new StubQuestion(QUESTION, Optional.empty());
      if (!site.questions().equals(List.of(asked))) {
        throw new AssertionError("The stub was asked " + site.questions());
      }
    }
  }
}
