package ai.mcbi.net;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ai.mcbi.account.AccountClient;
import ai.mcbi.account.AccountFile;
import ai.mcbi.account.AccountState;
import ai.mcbi.account.Credentials;
import ai.mcbi.account.SavedAccount;
import ai.mcbi.ask.OracleClient;
import ai.mcbi.config.ConfigFile;
import ai.mcbi.config.ConfigState;
import ai.mcbi.share.ItemCount;
import ai.mcbi.share.SharedDetails;
import ai.mcbi.share.WorldDetails;
import ai.mcbi.share.WorldSharing;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Every request the mod makes without sharing, byte for byte. The expected text was recorded from
// the mod without the sharing feature.
class UnsharedRequestsTest {
  private static final String REFUSAL = "500 Internal Server Error\n{\"error\": \"internal\"}";
  private static final Optional<Credentials> SIGNED_IN =
      Optional.of(new Credentials("token-1", "steve"));
  private static final Optional<Credentials> SIGNED_OUT = Optional.empty();
  private static final WorldDetails DETAILS =
      new WorldDetails(
          "26.4",
          "minecraft:overworld",
          Optional.of("minecraft:plains"),
          Optional.of("minecraft:iron_pickaxe"),
          List.of(new ItemCount("minecraft:cobblestone", 128)));

  @TempDir Path folder;

  @Test
  void aQuestionSendsOnlyTheQuestion() throws IOException {
    assertSendsOnlyTheQuestion(SIGNED_IN, "{\"share_world_details\": false}");
    assertSendsOnlyTheQuestion(SIGNED_IN, "{}");
    assertSendsOnlyTheQuestion(SIGNED_OUT, "{\"share_world_details\": true}");
    assertSendsOnlyTheQuestion(SIGNED_OUT, "{\"share_world_details\": false}");
    assertSendsOnlyTheQuestion(SIGNED_OUT, "{}");
  }

  @Test
  void accountRequestsSendOnlyTheTokenOrTheCode() throws IOException {
    try (var server = new RecordingServer(REFUSAL, REFUSAL, REFUSAL, REFUSAL, REFUSAL)) {
      final var client = new AccountClient(server.site());

      client.fetchAccountsRequired();
      client.startLink();
      client.collectToken("device-code-1");
      client.checkAccount("token-1");
      client.unlink("token-1");

      assertEquals(
          List.of(
              """
              GET /api/mod/settings HTTP/1.1
              Host: 127.0.0.1:PORT
              User-Agent: test-agent

              """,
              """
              POST /api/mod/link HTTP/1.1
              Content-Length: 0
              Host: 127.0.0.1:PORT
              User-Agent: test-agent

              """,
              """
              POST /api/mod/token HTTP/1.1
              Content-Length: 31
              Host: 127.0.0.1:PORT
              Content-Type: application/json
              User-Agent: test-agent

              {"device_code":"device-code-1"}\
              """,
              """
              GET /api/mod/account HTTP/1.1
              Host: 127.0.0.1:PORT
              Authorization: Bearer token-1
              User-Agent: test-agent

              """,
              """
              POST /api/mod/unlink HTTP/1.1
              Content-Length: 0
              Host: 127.0.0.1:PORT
              Authorization: Bearer token-1
              User-Agent: test-agent

              """),
          withPlainLineBreaks(server.requests()));
    }
  }

  private void assertSendsOnlyTheQuestion(Optional<Credentials> credentials, String configText)
      throws IOException {
    final Path path = folder.resolve(ConfigFile.NAME);
    Files.writeString(path, configText);
    final var account =
        new AccountState(
            folder.resolve(AccountFile.NAME), new SavedAccount(Optional.empty(), credentials));
    try (var server = new RecordingServer(REFUSAL)) {
      final var sharing =
          new WorldSharing(account, new ConfigState(path, ConfigFile.load(path)), server.site());
      final Optional<SharedDetails> shared = sharing.share(() -> DETAILS);

      new OracleClient(server.site(), token -> {}).ask("how do I find \"ancient debris\"", shared);

      assertEquals(
          List.of(
              """
              POST /api/oracle HTTP/1.1
              Content-Length: 47
              Host: 127.0.0.1:PORT
              Content-Type: application/json
              User-Agent: test-agent

              {"question":"how do I find \\"ancient debris\\""}\
              """),
          withPlainLineBreaks(server.requests()));
    }
  }

  private static List<String> withPlainLineBreaks(List<String> requests) {
    return requests.stream().map(request -> request.replace("\r\n", "\n")).toList();
  }
}
