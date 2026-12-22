package ai.mcbi.gametest;

import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

// Asks while mcbi.ai refuses in each way the player has a message for, and then while it is
// offline.
public final class FailuresGameTest implements FabricClientGameTest {
  private static final String QUESTION = "/mcbi how do I find ancient debris";

  // Chosen: one on each side of the minute at which the message starts to count minutes.
  private static final int RETRY_SOON_SECONDS = 30;
  private static final int RETRY_LATER_MINUTES = 10;
  private static final int SECONDS_PER_MINUTE = 60;

  // mcbi.ai's own refusal, and the one of the gateway in front of it when an answer takes too long.
  private static final int HTTP_UNAVAILABLE = 503;
  private static final int HTTP_GATEWAY_TIMEOUT = 504;

  @Override
  public void runTest(ClientGameTestContext context) {
    try (TestSingleplayerContext world = context.worldBuilder().create()) {
      final var player = new TestPlayer(context, world.getServer());
      try (StubSite site = StubSite.start()) {
        site.answerWith(StubReply.rateLimited(RETRY_SOON_SECONDS));
        expectFailure(player, PlayerText.of("mcbi.ask.failure.rate_limited_soon"));
        player.takeScreenshot("failures-rate-limited-soon");

        site.answerWith(StubReply.rateLimited(RETRY_LATER_MINUTES * SECONDS_PER_MINUTE));
        expectFailure(
            player, PlayerText.of("mcbi.ask.failure.rate_limited_minutes", RETRY_LATER_MINUTES));
        player.takeScreenshot("failures-rate-limited");

        site.answerWith(StubReply.error(HTTP_UNAVAILABLE, "daily-budget-exhausted"));
        expectFailure(player, PlayerText.of("mcbi.ask.failure.daily_limit_reached"));
        player.takeScreenshot("failures-daily-limit");

        site.answerWith(StubReply.error(HTTP_GATEWAY_TIMEOUT, "timeout"));
        expectFailure(player, PlayerText.of("mcbi.ask.failure.timed_out"));
        player.takeScreenshot("failures-timed-out");
      }
      // Nothing listens at the stub's address now.
      expectFailure(player, PlayerText.of("mcbi.ask.failure.offline"));
      player.takeScreenshot("failures-offline");
    }
  }

  private static void expectFailure(TestPlayer player, String message) {
    player.type(QUESTION);
    player.waitForChat(List.of(PlayerText.of("mcbi.ask.asking"), message));
  }
}
