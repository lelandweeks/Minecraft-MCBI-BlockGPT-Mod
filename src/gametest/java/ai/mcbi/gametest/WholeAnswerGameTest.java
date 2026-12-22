package ai.mcbi.gametest;

import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

// Asks a question with a long answer while signed in, without pictures and with them.
public final class WholeAnswerGameTest implements FabricClientGameTest {
  private static final String QUESTION = "/mcbi how do I find ancient debris";

  @Override
  public void runTest(ClientGameTestContext context) {
    try (StubSite site = StubSite.start();
        TestSingleplayerContext world = context.worldBuilder().create()) {
      final var player = new TestPlayer(context, world.getServer());
      TestAccount.signIn(player);
      player.type(QUESTION);
      player.waitForChat(
          List.of(
              PlayerText.of("mcbi.ask.asking"),
              StubAnswers.FIRST_PARAGRAPH,
              StubAnswers.SECOND_PARAGRAPH,
              StubAnswers.THIRD_PARAGRAPH));
      player.takeScreenshot("whole-answer");

      site.answerWith(StubAnswers.WITH_PICTURES);
      player.type(QUESTION);
      player.waitForChat(
          List.of(
              PlayerText.of("mcbi.ask.asking"),
              StubAnswers.FIRST_PARAGRAPH,
              StubAnswers.SECOND_PARAGRAPH,
              StubAnswers.THIRD_PARAGRAPH,
              PlayerText.of("mcbi.ask.full_answer")));
      player.takeScreenshot("whole-answer-with-pictures");
      TestAccount.signOut(player);
    }
  }
}
