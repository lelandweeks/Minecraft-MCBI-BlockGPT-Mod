package ai.mcbi.net;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.net.ConnectException;
import java.net.ProtocolException;
import org.junit.jupiter.api.Test;

class ExceptionTextTest {
  @Test
  void holdsTheClassAndTheMessage() {
    assertEquals(
        "java.io.IOException: HTTP/1.1 header parser received no bytes",
        ExceptionText.describe(new IOException("HTTP/1.1 header parser received no bytes")));
    assertEquals("java.net.ConnectException", ExceptionText.describe(new ConnectException()));
  }

  @Test
  void leavesOutAReplyQuotedInTheMessage() {
    assertEquals(
        "java.net.ProtocolException: Invalid status line: (reply left out)",
        ExceptionText.describe(
            new ProtocolException("Invalid status line: \"{\"token\":\"mt_Zk81-qR\"}\"")));
    assertEquals(
        "java.net.ProtocolException: Invalid status line: (reply left out)",
        ExceptionText.describe(new ProtocolException("Invalid status line: \"one\ntwo\"")));
  }
}
