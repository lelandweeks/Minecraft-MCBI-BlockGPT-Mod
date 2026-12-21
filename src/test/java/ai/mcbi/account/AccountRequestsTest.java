package ai.mcbi.account;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ai.mcbi.net.RecordingServer;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;

// Every account request, byte for byte.
class AccountRequestsTest {
  private static final String REFUSAL = "500 Internal Server Error\n{\"error\": \"internal\"}";

  @Test
  void accountRequestsSendOnlyTheTokenOrTheCode() throws IOException {
    try (var server = new RecordingServer(REFUSAL, REFUSAL, REFUSAL, REFUSAL, REFUSAL)) {
      final var client = new AccountClient(server.site());

      client.fetchLinkRequired();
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

  private static List<String> withPlainLineBreaks(List<String> requests) {
    return requests.stream().map(request -> request.replace("\r\n", "\n")).toList();
  }
}
