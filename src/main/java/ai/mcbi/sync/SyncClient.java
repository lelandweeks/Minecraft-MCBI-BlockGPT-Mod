package ai.mcbi.sync;

import ai.mcbi.account.AccountFailure;
import ai.mcbi.account.ModApi;
import ai.mcbi.account.Reply;
import ai.mcbi.journal.WorldRecord;
import ai.mcbi.net.Site;
import ai.mcbi.net.TokenHeaders;
import com.google.gson.JsonObject;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;

// Every request that carries world history goes through here, and none starts unless it is allowed.
// Every request blocks, so none runs on the client thread.
public final class SyncClient {
  private static final String WORLDS = "worlds/";

  // Chosen: 4 MiB, the most one request or page holds, takes 67 s at half a megabit a second.
  private static final Duration TIMEOUT = Duration.ofSeconds(120);

  // Chosen: a page holds about 4 MiB of lines, and each line comes back with its computer's id. 16
  // MiB leaves room for both.
  private static final long MEMORY_MAX_BYTES = 16L * 1024 * 1024;

  // Chosen: as AccountClient's, an answer is one short JSON object and an error page a few KiB.
  private static final long ANSWER_MAX_BYTES = 64 * 1024;

  private final ModApi api;
  private final Consumer<String> tokenRefused;

  // Guards the two fields below, so no request starts after the permission is gone.
  private final Object lock = new Object();
  private Optional<String> token = Optional.empty();
  private CompletableFuture<HttpResponse<String>> inFlight =
      CompletableFuture.completedFuture(null);

  // tokenRefused takes the token mcbi.ai refused, on the thread that asked.
  public SyncClient(Site site, TokenHeaders headers, Consumer<String> tokenRefused) {
    this.api = new ModApi(site, headers);
    this.tokenRefused = tokenRefused;
  }

  // The token to send world history with. A change stops the request in flight. False when
  // it is the same token as before. Any thread.
  public boolean allow(Optional<String> allowed) {
    synchronized (lock) {
      if (token.equals(allowed)) {
        return false;
      }
      token = allowed;
      inFlight.cancel(true);
      return true;
    }
  }

  // Empty while world history may not be sent. Any thread.
  public Optional<String> token() {
    synchronized (lock) {
      return token;
    }
  }

  public SendAnswer send(WorldRecord world, int fromEvent, List<JsonObject> lines) {
    final String body = SyncJson.request(world, fromEvent, lines);
    final Reply reply =
        sendIfAllowed(
            "worlds/sync",
            allowed ->
                api.requestWithToken(WORLDS + "sync", allowed)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8)),
            ANSWER_MAX_BYTES);
    return switch (reply) {
      case Reply.Answered answered -> SyncJson.parseSend(answered);
      case Reply.Unanswered unanswered -> new SendAnswer.Failed();
    };
  }

  // The events of every computer but exceptDevice.
  public MemoryAnswer fetchMemory(WorldRecord world, String exceptDevice, Optional<String> cursor) {
    final String address =
        worldAddress(world)
            + "/memory?device_id="
            + exceptDevice
            + cursor.map(since -> "&since=" + Site.encodeUriComponent(since)).orElse("");
    final Reply reply =
        sendIfAllowed(
            "worlds/memory",
            allowed -> api.requestWithToken(address, allowed).GET(),
            MEMORY_MAX_BYTES);
    return switch (reply) {
      case Reply.Answered answered -> SyncJson.parseMemory(answered);
      case Reply.Unanswered unanswered -> new MemoryAnswer.Failed();
    };
  }

  // False when mcbi.ai may still hold the world. Carries no world history, so it needs only the
  // link.
  public boolean delete(WorldRecord world, String linkedToken) {
    if (!api.canSendSecrets()) {
      return false;
    }
    final HttpRequest.Builder request =
        api.requestWithToken(worldAddress(world), linkedToken).DELETE();
    final Reply reply =
        api.await("worlds/delete", api.start(request, TIMEOUT, ANSWER_MAX_BYTES), TIMEOUT);
    if (!(reply instanceof Reply.Answered answered)) {
      return false;
    }
    reportRefusedToken(answered, linkedToken);
    if (answered.status() != SyncJson.HTTP_NO_CONTENT) {
      SyncJson.warn("delete the world", answered);
      return false;
    }
    return true;
  }

  // endpoint is only for the log, which must not hold a server's address.
  private Reply sendIfAllowed(
      String endpoint, Function<String, HttpRequest.Builder> request, long bodyMaxBytes) {
    final CompletableFuture<HttpResponse<String>> response;
    final String allowed;
    synchronized (lock) {
      if (token.isEmpty() || !api.canSendSecrets()) {
        return new Reply.Unanswered(AccountFailure.UNEXPECTED);
      }
      allowed = token.get();
      response = api.start(request.apply(allowed), TIMEOUT, bodyMaxBytes);
      inFlight = response;
    }
    final Reply reply = api.await(endpoint, response, TIMEOUT);
    if (reply instanceof Reply.Answered answered) {
      reportRefusedToken(answered, allowed);
    }
    return reply;
  }

  private void reportRefusedToken(Reply.Answered answered, String refused) {
    if (answered.status() == SyncJson.HTTP_UNAUTHORIZED) {
      tokenRefused.accept(refused);
    }
  }

  private static String worldAddress(WorldRecord world) {
    return WORLDS + Site.encodeUriComponent(world.world().id());
  }
}
