package ai.mcbi.account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import ai.mcbi.net.RecordingServer;
import ai.mcbi.net.TokenHeaders;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

// Every account request, byte for byte.
class AccountRequestsTest {
  private static final String REFUSAL = "500 Internal Server Error\n{\"error\": \"internal\"}";

  @Test
  void accountRequestsSendOnlyWhatTheReadmeLists() throws IOException {
    try (var server = new RecordingServer(REFUSAL, REFUSAL, REFUSAL, REFUSAL, REFUSAL)) {
      final var client =
          new AccountClient(server.site(), new TokenHeaders(() -> Optional.of("device-1")));

      client.fetchLinkRequired();
      client.startLink(Optional.of("macos"));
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
              Content-Length: 14
              Host: 127.0.0.1:PORT
              Content-Type: application/json
              User-Agent: test-agent

              {"os":"macos"}\
              """,
              """
              POST /api/mod/token HTTP/1.1
              Content-Length: 54
              Host: 127.0.0.1:PORT
              Content-Type: application/json
              User-Agent: test-agent

              {"device_code":"device-code-1","device_id":"device-1"}\
              """,
              """
              GET /api/mod/account HTTP/1.1
              Host: 127.0.0.1:PORT
              Authorization: Bearer token-1
              MCBI-Device-Id: device-1
              User-Agent: test-agent

              """,
              """
              POST /api/mod/unlink HTTP/1.1
              Content-Length: 0
              Host: 127.0.0.1:PORT
              Authorization: Bearer token-1
              MCBI-Device-Id: device-1
              User-Agent: test-agent

              """),
          withPlainLineBreaks(server.requests()));
    }
  }

  @Test
  void anUnknownSystemAndAMissingDeviceIdAreLeftOut() throws IOException {
    try (var server = new RecordingServer(REFUSAL, REFUSAL, REFUSAL)) {
      final var client = new AccountClient(server.site(), new TokenHeaders(Optional::empty));

      client.startLink(Optional.empty());
      client.collectToken("device-code-1");
      client.checkAccount("token-1");

      assertFalse(server.requests().getLast().contains("MCBI-Device-Id"));
      assertEquals(
          List.of("{}", "{\"device_code\":\"device-code-1\"}"),
          server.requests().stream()
              .limit(2)
              .map(request -> request.substring(request.indexOf("\r\n\r\n") + 4))
              .toList());
    }
  }

  private static List<String> withPlainLineBreaks(List<String> requests) {
    return requests.stream().map(request -> request.replace("\r\n", "\n")).toList();
  }
}
