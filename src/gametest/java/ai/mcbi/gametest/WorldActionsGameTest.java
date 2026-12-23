package ai.mcbi.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

// Asks one question for each world action whose answer a new world has, which the stub answers with
// that action.
public final class WorldActionsGameTest implements FabricClientGameTest {
  private static final String DIRECTION = "(north|south)?(east|west)?";
  private static final String NUMBER = "[\\d,]+";

  @Override
  public void runTest(ClientGameTestContext context) {
    try (StubSite site = StubSite.start();
        TestSingleplayerContext world = context.worldBuilder().create()) {
      final var player = new TestPlayer(context, world.getServer());
      final var questions = new Questions(site, player);
      player.waitForChunks();

      questions.ask(
          "least_explored",
          "{}",
          PlayerText.matching("mcbi.answers.directions.least", DIRECTION, NUMBER),
          PlayerText.matching("mcbi.answers.directions.most", DIRECTION, NUMBER));
      player.takeScreenshot("directions");
      // The flat world is all plains.
      questions.ask(
          "nearest_biome",
          "{\"biome\":\"minecraft:plains\"}",
          PlayerText.matching(
              "mcbi.answers.biome.found",
              Pattern.quote(PlayerText.of("biome.minecraft.plains")),
              "\\[-?\\d+, ~, -?\\d+\\]",
              "\\d+ blocks?"));
      questions.ask(
          "nearest_biome",
          "{\"biome\":\"minecraft:cherry_grove\"}",
          PlayerText.exactly(
              "mcbi.answers.biome.none", PlayerText.of("biome.minecraft.cherry_grove")));
      questions.ask(
          "nearest_biome",
          "{\"biome\":\"minecraft:no_such_biome\"}",
          PlayerText.exactly("mcbi.answers.no_biome", "minecraft:no_such_biome"));
      questions.ask(
          "find_trade",
          "{\"item\":\"minecraft:no_such_item\",\"side\":\"buys\"}",
          PlayerText.exactly("mcbi.answers.no_item", "minecraft:no_such_item"));
      questions.ask(
          "session_summary",
          "{\"session\":\"current\"}",
          PlayerText.matching("mcbi.answers.session.current", ".+ min"),
          PlayerText.matching("mcbi.answers.session.chunks", NUMBER));
      questions.ask(
          "session_summary",
          "{\"session\":\"last\"}",
          PlayerText.exactly("mcbi.answers.session.first"));
      questions.ask("list_portals", "{}", PlayerText.exactly("mcbi.answers.portals.none"));
      questions.ask("sign_out", "{}", PlayerText.exactly("mcbi.account.signout.not_signed_in"));
      questions.ask(
          "sign_in",
          "{}",
          PlayerText.matching(
              "mcbi.account.signin.code", Pattern.quote(StubSite.USER_CODE), "\\d+ minutes"),
          PlayerText.exactly("mcbi.account.signin.link"),
          PlayerText.exactly("mcbi.account.signed_in", StubSite.HANDLE));
      questions.ask("sign_out", "{}", PlayerText.exactly("mcbi.account.signed_out"));
    }
  }

  private record Questions(StubSite site, TestPlayer player) {
    private void ask(String action, String args, Pattern... answer) {
      site.answerWith(StubAnswers.worldAction(action, args));
      player.type("/mcbi a question about my world");
      final var expected = new ArrayList<Pattern>();
      expected.add(PlayerText.exactly("mcbi.ask.asking"));
      expected.addAll(List.of(answer));
      player.waitForChatMatching(expected);
    }
  }
}
