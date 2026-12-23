package ai.mcbi.ask;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ai.mcbi.net.RecordingServer;
import ai.mcbi.net.TokenHeaders;
import ai.mcbi.share.ItemCount;
import ai.mcbi.share.WorldDetails;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

// The answers are written from mcbi.ai's contract.
class OracleClientTest {
  private static final String QUESTION = "what can I craft to mine faster";
  private static final String ANSWER =
      "200 OK\n"
          + "{\"type\":\"answer_id\",\"id\":\"abc\"}\n"
          + "{\"type\":\"text\",\"text\":\"A diamond pickaxe.\\n\\nMore\"}\n"
          + "{\"type\":\"done\"}\n";
  private static final String TOKEN_INVALID = "401 Unauthorized\n{\"error\": \"token-invalid\"}";
  private static final AskOutcome ANSWERED =
      new AskOutcome.Answered("A diamond pickaxe.", Optional.of("abc"));
  private static final AskOutcome ANSWERED_WHOLE =
      new AskOutcome.AnsweredWhole(
          List.of("A diamond pickaxe.", "More"), Optional.of("abc"), false);
  private static final String TOKEN = "token-1";
  private static final WorldDetails DETAILS =
      new WorldDetails(
          "26.4",
          "minecraft:overworld",
          new BlockPos(120, 64, -30),
          Optional.of("minecraft:plains"),
          Optional.of("minecraft:iron_pickaxe"),
          List.of(new ItemCount("minecraft:cobblestone", 128)),
          Optional.empty());

  private final List<String> refusedTokens = new ArrayList<>();

  @Test
  void aLinkedQuestionCarriesTheTokenAndGetsTheWholeAnswer() throws IOException {
    try (var server = new RecordingServer(ANSWER)) {
      assertEquals(ANSWERED_WHOLE, client(server).askWhole(QUESTION, DETAILS, TOKEN));

      assertEquals(List.of(linkedRequest()), server.requests());
      assertEquals(List.of(), refusedTokens);
    }
  }

  @Test
  void aQuestionWithNoLinkCarriesTheDetailsAndNoToken() throws IOException {
    try (var server = new RecordingServer(ANSWER)) {
      assertEquals(ANSWERED, client(server).askFirstParagraph(QUESTION, DETAILS));

      assertEquals(List.of(unlinkedRequest()), server.requests());
    }
  }

  @Test
  void aRefusedTokenLeadsToOneRetryWithoutIt() throws IOException {
    try (var server = new RecordingServer(TOKEN_INVALID, ANSWER)) {
      assertEquals(ANSWERED, client(server).askWhole(QUESTION, DETAILS, TOKEN));

      assertEquals(List.of(linkedRequest(), unlinkedRequest()), server.requests());
      assertEquals(List.of(TOKEN), refusedTokens);
    }
  }

  @Test
  void aRefusalOfTheRetryIsNotRetried() throws IOException {
    try (var server = new RecordingServer(TOKEN_INVALID, TOKEN_INVALID, ANSWER)) {
      assertEquals(
          new AskOutcome.Failed(Failure.REFUSED),
          client(server).askWhole(QUESTION, DETAILS, TOKEN));

      assertEquals(List.of(linkedRequest(), unlinkedRequest()), server.requests());
    }
  }

  @Test
  void anyOtherRefusalOfALinkedQuestionIsNotRetried() throws IOException {
    try (var server = new RecordingServer("503 Busy\n{\"error\": \"oracle-busy\"}", ANSWER)) {
      assertEquals(
          new AskOutcome.Failed(Failure.BUSY), client(server).askWhole(QUESTION, DETAILS, TOKEN));

      assertEquals(1, server.requests().size());
      assertEquals(List.of(), refusedTokens);
    }
  }

  private OracleClient client(RecordingServer server) {
    return new OracleClient(
        server.site(), new TokenHeaders(() -> Optional.of("device-1")), refusedTokens::add);
  }

  private static String linkedRequest() {
    return request("Authorization: Bearer token-1\r\n", "MCBI-Device-Id: device-1\r\n");
  }

  private static String unlinkedRequest() {
    return request("", "");
  }

  private static String request(String authorization, String deviceId) {
    final String body =
        "{\"question\":\"what can I craft to mine faster\",\"context\":{"
            + "\"game_version\":\"26.4\",\"dimension\":\"minecraft:overworld\","
            + "\"position\":{\"x\":120,\"y\":64,\"z\":-30},"
            + "\"biome\":\"minecraft:plains\",\"held_item\":\"minecraft:iron_pickaxe\","
            + "\"inventory\":[{\"id\":\"minecraft:cobblestone\",\"count\":128}],\"ender_chest\":null}}";
    return "POST /api/oracle HTTP/1.1\r\n"
        + ("Content-Length: " + body.length() + "\r\n")
        + "Host: 127.0.0.1:PORT\r\n"
        + authorization
        + "Content-Type: application/json\r\n"
        + deviceId
        + "User-Agent: test-agent\r\n\r\n"
        + body;
  }
}
