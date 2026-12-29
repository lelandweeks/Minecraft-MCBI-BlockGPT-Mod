package ai.mcbi.gametest;

import ai.mcbi.net.Site;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

// Stands in for mcbi.ai on this computer, at the address the run sets in mcbi.address. Answers the
// paths the tests need; every other path is not found.
final class StubSite implements AutoCloseable {
  static final String TOKEN = "game-test-token";
  static final String HANDLE = "GameTester";
  static final String USER_CODE = "GAME-TEST";
  // Within the one minute to one hour AccountJson takes; mcbi.ai sends the same.
  static final int CODE_LASTS_MINUTES = 10;

  private static final int SECONDS_PER_MINUTE = 60;
  // The shortest AccountJson takes, so a sign-in takes a few seconds.
  private static final int POLL_INTERVAL_SECONDS = 1;
  // Chosen: enough to show that the mod keeps asking.
  private static final int PENDING_POLLS = 3;

  // OracleClient's own first paragraph timeout.
  private static final int LONGEST_HOLD_SECONDS = 30;

  private static final int HTTP_BAD_REQUEST = 400;
  private static final int HTTP_NOT_FOUND = 404;
  // HttpServer's own default backlog.
  private static final int DEFAULT_BACKLOG = 0;
  private static final int NO_BODY = -1;

  static final String PLACE_NAMES_PATH = "/api/mod/places/names";
  static final String PLACE_NAME = "Far island";

  private static final Pattern MEMORY_PATH = Pattern.compile("/api/mod/worlds/[^/]+/memory");

  private final HttpServer server;
  private final List<String> requests = new CopyOnWriteArrayList<>();
  private final List<StubQuestion> questions = new CopyOnWriteArrayList<>();
  private final List<JsonObject> questionContexts = new CopyOnWriteArrayList<>();
  private final List<JsonObject> syncedLines = new CopyOnWriteArrayList<>();
  private final List<String> unlinkedTokens = new CopyOnWriteArrayList<>();
  private volatile StubReply answer = StubAnswers.WITHOUT_PICTURES;
  private volatile int pollsLeft = PENDING_POLLS;
  private volatile CountDownLatch answerGate = new CountDownLatch(0);

  private StubSite(HttpServer server) {
    this.server = server;
  }

  static StubSite start() {
    try {
      final HttpServer server =
          HttpServer.create(
              new InetSocketAddress(InetAddress.getLoopbackAddress(), port()), DEFAULT_BACKLOG);
      final var site = new StubSite(server);
      server.createContext("/", site::respond);
      server.start();
      return site;
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not start the stub of mcbi.ai", exception);
    }
  }

  static int port() {
    return address().getPort();
  }

  void answerWith(StubReply reply) {
    answer = reply;
  }

  // The next questions get their answer only after sendHeldAnswer.
  void holdAnswer() {
    answerGate = new CountDownLatch(1);
  }

  void sendHeldAnswer() {
    answerGate.countDown();
  }

  // The address and whole body of every request, oldest first.
  List<String> requests() {
    return List.copyOf(requests);
  }

  List<StubQuestion> questions() {
    return List.copyOf(questions);
  }

  // The details sent with each question, oldest first.
  List<JsonObject> questionContexts() {
    return List.copyOf(questionContexts);
  }

  // The world history lines the mod has sent, oldest first.
  List<JsonObject> syncedLines() {
    return List.copyOf(syncedLines);
  }

  List<String> unlinkedTokens() {
    return List.copyOf(unlinkedTokens);
  }

  URI approvalUri() {
    return address().resolve("/link?code=" + USER_CODE);
  }

  URI answerUri() {
    return address().resolve("/blockgpt/a/" + StubAnswers.ANSWER_ID);
  }

  @Override
  public void close() {
    server.stop(0);
  }

  private void respond(HttpExchange exchange) throws IOException {
    final String body =
        new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    requests.add(exchange.getRequestURI() + "\n" + body);
    final StubReply reply = reply(exchange, body);
    if (reply.retryAfterSeconds().isPresent()) {
      exchange.getResponseHeaders().set("Retry-After", reply.retryAfterSeconds().get().toString());
    }
    final byte[] bytes = reply.body().getBytes(StandardCharsets.UTF_8);
    exchange.sendResponseHeaders(reply.status(), bytes.length == 0 ? NO_BODY : bytes.length);
    try (OutputStream response = exchange.getResponseBody()) {
      response.write(bytes);
    }
  }

  private StubReply reply(HttpExchange exchange, String body) {
    final Optional<String> authorization =
        Optional.ofNullable(exchange.getRequestHeaders().getFirst("Authorization"));
    final String path = exchange.getRequestURI().getPath();
    return switch (path) {
      case "/api/oracle" -> answerQuestion(body, authorization);
      case "/api/mod/link" -> startLink();
      case "/api/mod/token" -> pollForToken();
      case "/api/mod/unlink" -> unlink(authorization);
      case "/api/mod/worlds/sync" -> takeLines(body);
      case PLACE_NAMES_PATH -> namePlaces(body);
      default -> MEMORY_PATH.matcher(path).matches() ? sendMemory() : StubReply.NOT_FOUND;
    };
  }

  private StubReply answerQuestion(String body, Optional<String> authorization) {
    final JsonObject request = parse(body);
    questions.add(new StubQuestion(request.get("question").getAsString(), authorization));
    questionContexts.add(request.getAsJsonObject("context"));
    waitWhileHeld();
    return answer;
  }

  private void waitWhileHeld() {
    try {
      if (!answerGate.await(LONGEST_HOLD_SECONDS, TimeUnit.SECONDS)) {
        throw new IllegalStateException("The test never sent the held answer");
      }
    } catch (InterruptedException exception) {
      throw new IllegalStateException("Stopped while an answer was held", exception);
    }
  }

  private StubReply startLink() {
    pollsLeft = PENDING_POLLS;
    final var code = new JsonObject();
    code.addProperty("device_code", "game-test-device");
    code.addProperty("user_code", USER_CODE);
    code.addProperty("verification_url_complete", approvalUri().toString());
    code.addProperty("expires_in", CODE_LASTS_MINUTES * SECONDS_PER_MINUTE);
    code.addProperty("interval", POLL_INTERVAL_SECONDS);
    return StubReply.ok(code.toString());
  }

  // Approves with the world backup off, so a test that needs it turns it on in the settings.
  private StubReply pollForToken() {
    if (pollsLeft > 0) {
      pollsLeft--;
      return StubReply.error(HTTP_BAD_REQUEST, "authorization_pending");
    }
    final var account = new JsonObject();
    account.addProperty("token", TOKEN);
    account.addProperty("handle", HANDLE);
    account.addProperty("world_history", false);
    return StubReply.ok(account.toString());
  }

  private StubReply unlink(Optional<String> authorization) {
    unlinkedTokens.add(authorization.orElse(""));
    return StubReply.NO_CONTENT;
  }

  private StubReply takeLines(String body) {
    final JsonObject request = parse(body);
    final JsonArray events = request.getAsJsonArray("events");
    for (JsonElement event : events) {
      syncedLines.add(event.getAsJsonObject());
    }
    final var counted = new JsonObject();
    counted.addProperty("confirmed_event", request.get("from_event").getAsInt() + events.size());
    return StubReply.ok(counted.toString());
  }

  // Knows a world once it has lines of it, and has none from another computer.
  private StubReply sendMemory() {
    return syncedLines.isEmpty()
        ? StubReply.error(HTTP_NOT_FOUND, "unknown-world")
        : StubReply.ok("{\"events\":[],\"cursor\":\"game-test-cursor\"}");
  }

  // Names the places in the End, and no other.
  private static StubReply namePlaces(String body) {
    final var names = new JsonArray();
    for (JsonElement place : parse(body).getAsJsonArray("places")) {
      names.add(
          place.getAsJsonObject().get("dimension").getAsString().equals("minecraft:the_end")
              ? parse("{\"name\":\"" + PLACE_NAME + "\",\"kind\":\"outpost\"}")
              : JsonNull.INSTANCE);
    }
    final var answer = new JsonObject();
    answer.add("names", names);
    return StubReply.ok(answer.toString());
  }

  private static URI address() {
    return URI.create(System.getProperty(Site.ADDRESS_PROPERTY));
  }

  private static JsonObject parse(String body) {
    return JsonParser.parseString(body).getAsJsonObject();
  }
}
