package ai.mcbi.gametest;

import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

// Answers every question sent to /api/oracle with one paragraph, in mcbi.ai's answer stream format
// as OracleClientTest writes it. Every other path is not found.
final class StubSite implements AutoCloseable {
  private static final String ANSWER =
      "{\"type\":\"answer_id\",\"id\":\"game-test\"}\n"
          + "{\"type\":\"text\",\"text\":\"Mine around y 15 in the Nether.\\n\\nMore\"}\n"
          + "{\"type\":\"done\"}\n";

  private static final int HTTP_OK = 200;
  private static final int HTTP_NOT_FOUND = 404;
  // HttpServer's own default backlog.
  private static final int DEFAULT_BACKLOG = 0;
  private static final int NO_BODY = -1;

  private final HttpServer server;
  private final List<String> questions = new CopyOnWriteArrayList<>();
  private volatile boolean hasAnswered;

  private StubSite(HttpServer server) {
    this.server = server;
  }

  static StubSite start(int port) throws IOException {
    final HttpServer server =
        HttpServer.create(
            new InetSocketAddress(InetAddress.getLoopbackAddress(), port), DEFAULT_BACKLOG);
    final var site = new StubSite(server);
    server.createContext("/", site::notFound);
    server.createContext("/api/oracle", site::answer);
    server.start();
    return site;
  }

  boolean hasAnswered() {
    return hasAnswered;
  }

  List<String> questions() {
    return List.copyOf(questions);
  }

  @Override
  public void close() {
    server.stop(0);
  }

  private void answer(HttpExchange exchange) throws IOException {
    try (InputStream body = exchange.getRequestBody()) {
      final String request = new String(body.readAllBytes(), StandardCharsets.UTF_8);
      questions.add(
          JsonParser.parseString(request).getAsJsonObject().get("question").getAsString());
    }
    final byte[] answer = ANSWER.getBytes(StandardCharsets.UTF_8);
    exchange.sendResponseHeaders(HTTP_OK, answer.length);
    try (OutputStream response = exchange.getResponseBody()) {
      response.write(answer);
    }
    hasAnswered = true;
  }

  private void notFound(HttpExchange exchange) throws IOException {
    exchange.sendResponseHeaders(HTTP_NOT_FOUND, NO_BODY);
    exchange.close();
  }
}
