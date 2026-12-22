package ai.mcbi.net;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

// A web server on this computer that keeps each request's bytes as text and sends back the given
// answers in order.
public final class RecordingServer implements AutoCloseable {
  private static final String HEADERS_END = "\r\n\r\n";
  private static final String CONTENT_LENGTH = "Content-Length: ";

  private final ServerSocket socket;
  private final Deque<String> answers;
  private final List<String> requests = new CopyOnWriteArrayList<>();

  // Each answer is a status line's end, such as "200 OK", then a line break and the body.
  public RecordingServer(String... answers) throws IOException {
    this.socket = new ServerSocket(0, 0, InetAddress.getByName("127.0.0.1"));
    this.answers = new ArrayDeque<>(List.of(answers));
    Thread.ofVirtual().start(this::serve);
  }

  public Site site() {
    return new Site(URI.create("http://127.0.0.1:" + socket.getLocalPort()), "test-agent");
  }

  // With the port, which differs on every run, replaced by PORT.
  public List<String> requests() {
    return requests.stream()
        .map(request -> request.replace(":" + socket.getLocalPort(), ":PORT"))
        .toList();
  }

  @Override
  public void close() throws IOException {
    socket.close();
  }

  private void serve() {
    while (!answers.isEmpty()) {
      try (Socket connection = socket.accept()) {
        requests.add(readRequest(connection.getInputStream()));
        final String[] answer = answers.removeFirst().split("\n", 2);
        final String reply =
            "HTTP/1.1 " + answer[0] + "\r\nConnection: close" + HEADERS_END + answer[1];
        connection.getOutputStream().write(reply.getBytes(StandardCharsets.UTF_8));
      } catch (IOException exception) {
        return;
      }
    }
  }

  private static String readRequest(InputStream input) throws IOException {
    final var bytes = new ByteArrayOutputStream();
    while (!bytes.toString(StandardCharsets.UTF_8).endsWith(HEADERS_END)) {
      final int next = input.read();
      if (next == -1) {
        throw new EOFException("The request ended inside its headers");
      }
      bytes.write(next);
    }
    final int bodyLength =
        Arrays.stream(bytes.toString(StandardCharsets.UTF_8).split("\r\n"))
            .filter(line -> line.startsWith(CONTENT_LENGTH))
            .mapToInt(line -> Integer.parseInt(line.substring(CONTENT_LENGTH.length())))
            .findFirst()
            .orElse(0);
    bytes.write(input.readNBytes(bodyLength));
    return bytes.toString(StandardCharsets.UTF_8);
  }
}
