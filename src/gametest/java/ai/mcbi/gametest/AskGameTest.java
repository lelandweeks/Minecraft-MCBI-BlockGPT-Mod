package ai.mcbi.gametest;

import ai.mcbi.net.Site;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

// Starts a new world and asks one question with /mcbi, answered by a stub of mcbi.ai on this
// computer at the address the run sets in mcbi.address. A crash or a mixin error fails the run.
public final class AskGameTest implements FabricClientGameTest {
  private static final String QUESTION = "how do I find ancient debris";

  // The client ticks 20 times a second; 30 s is OracleClient's own answer timeout.
  private static final int ANSWER_TIMEOUT_TICKS = 30 * 20;

  // Chosen: one second for the answer to reach chat once the stub has sent it.
  private static final int SHOW_ANSWER_TICKS = 20;

  @Override
  public void runTest(ClientGameTestContext context) {
    final int port = URI.create(System.getProperty(Site.ADDRESS_PROPERTY)).getPort();
    try (StubSite site = StubSite.start(port);
        TestSingleplayerContext world = context.worldBuilder().create()) {
      context.runOnClient(client -> client.player.connection.sendCommand("mcbi " + QUESTION));
      context.waitFor(client -> site.hasAnswered(), ANSWER_TIMEOUT_TICKS);
      context.waitTicks(SHOW_ANSWER_TICKS);
      context.takeScreenshot("mcbi-answer");
      if (!site.questions().equals(List.of(QUESTION))) {
        throw new AssertionError("The stub was asked " + site.questions());
      }
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not start the stub of mcbi.ai", exception);
    }
  }
}
