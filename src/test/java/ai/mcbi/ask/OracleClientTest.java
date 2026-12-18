package ai.mcbi.ask;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ai.mcbi.net.RecordingServer;
import ai.mcbi.share.ItemCount;
import ai.mcbi.share.SharedDetails;
import ai.mcbi.share.WorldDetails;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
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
  private static final SharedDetails SHARED =
      new SharedDetails(
          "token-1",
          new WorldDetails(
              "26.4",
              "minecraft:overworld",
              Optional.of("minecraft:plains"),
              Optional.of("minecraft:iron_pickaxe"),
              List.of(new ItemCount("minecraft:cobblestone", 128))));

  private final List<String> refusedTokens = new ArrayList<>();

  @Test
  void aSharedQuestionCarriesTheTokenAndTheContext() throws IOException {
    try (var server = new RecordingServer(ANSWER)) {
      assertEquals(ANSWERED, ask(server, Optional.of(SHARED)));

      assertEquals(List.of(sharedRequest()), server.requests());
      assertEquals(List.of(), refusedTokens);
    }
  }

  @Test
  void aRefusedTokenLeadsToOnePlainRetry() throws IOException {
    try (var server = new RecordingServer(TOKEN_INVALID, ANSWER)) {
      assertEquals(ANSWERED, ask(server, Optional.of(SHARED)));

      assertEquals(List.of(sharedRequest(), plainRequest()), server.requests());
      assertEquals(List.of("token-1"), refusedTokens);
    }
  }

  @Test
  void aRefusalOfThePlainRetryIsNotRetried() throws IOException {
    try (var server = new RecordingServer(TOKEN_INVALID, TOKEN_INVALID, ANSWER)) {
      assertEquals(
          new AskOutcome.Failed(Failure.SIGN_IN_REQUIRED), ask(server, Optional.of(SHARED)));

      assertEquals(List.of(sharedRequest(), plainRequest()), server.requests());
    }
  }

  @Test
  void anyOtherRefusalOfASharedQuestionIsNotRetried() throws IOException {
    try (var server = new RecordingServer("503 Busy\n{\"error\": \"oracle-busy\"}", ANSWER)) {
      assertEquals(new AskOutcome.Failed(Failure.BUSY), ask(server, Optional.of(SHARED)));

      assertEquals(1, server.requests().size());
      assertEquals(List.of(), refusedTokens);
    }
  }

  @Test
  void aPlainQuestionAnswered401SignsNobodyOut() throws IOException {
    try (var server = new RecordingServer(TOKEN_INVALID, ANSWER)) {
      assertEquals(new AskOutcome.Failed(Failure.SIGN_IN_REQUIRED), ask(server, Optional.empty()));

      assertEquals(List.of(plainRequest()), server.requests());
      assertEquals(List.of(), refusedTokens);
    }
  }

  private AskOutcome ask(RecordingServer server, Optional<SharedDetails> shared) {
    return new OracleClient(server.site(), refusedTokens::add).ask(QUESTION, shared);
  }

  private static String sharedRequest() {
    return request(
        "Authorization: Bearer token-1\r\n",
        "{\"question\":\"what can I craft to mine faster\",\"context\":{"
            + "\"game_version\":\"26.4\",\"dimension\":\"minecraft:overworld\","
            + "\"biome\":\"minecraft:plains\",\"held_item\":\"minecraft:iron_pickaxe\","
            + "\"inventory\":[{\"id\":\"minecraft:cobblestone\",\"count\":128}]}}");
  }

  private static String plainRequest() {
    return request("", "{\"question\":\"what can I craft to mine faster\"}");
  }

  private static String request(String authorization, String body) {
    return "POST /api/oracle HTTP/1.1\r\n"
        + ("Content-Length: " + body.length() + "\r\n")
        + "Host: 127.0.0.1:PORT\r\n"
        + authorization
        + "Content-Type: application/json\r\n"
        + "User-Agent: test-agent\r\n\r\n"
        + body;
  }
}
