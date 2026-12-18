package ai.mcbi.account;

import ai.mcbi.Mcbi;
import ai.mcbi.net.ExceptionText;
import ai.mcbi.net.RetryAfter;
import ai.mcbi.net.Site;
import ai.mcbi.places.PlaceDetails;
import ai.mcbi.places.PlaceNamesAnswer;
import ai.mcbi.places.PlaceNamesJson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

// Calls mcbi.ai's /api/mod/ endpoints. Every method blocks, so none runs on the client thread.
public final class AccountClient {
  private static final String SETTINGS = "settings";
  private static final String LINK = "link";
  private static final String TOKEN = "token";
  private static final String ACCOUNT = "account";
  private static final String UNLINK = "unlink";
  private static final String PLACE_NAMES = "places/names";

  // Chosen: Cloudflare connections open in well under a second; 10 s allows a slow network.
  private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);

  // Chosen: longer than CONNECT_TIMEOUT, so a connection that never opens reads as offline; one
  // small JSON object needs far less. Counts from the request to the end of the body.
  private static final Duration ANSWER_TIMEOUT = Duration.ofSeconds(15);

  // Chosen: as long as a question may take, since BlockGPT writes the names too.
  private static final Duration PLACE_NAMES_TIMEOUT = Duration.ofSeconds(30);

  // Chosen: an answer is one short JSON object, and an error page from a gateway in front of
  // mcbi.ai runs to a few KiB; 64 KiB holds either.
  private static final long BODY_MAX_BYTES = 64 * 1024;

  private static final int HTTPS_PORT = 443;
  private static final int HTTP_PORT = 80;

  private final Site site;
  private final HttpClient http;

  public AccountClient(Site site) {
    this.site = site;
    // Never following a redirect keeps the token from going to any other address.
    this.http =
        HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
  }

  // Empty when mcbi.ai cannot be reached or its answer cannot be read.
  public Optional<Boolean> fetchAccountsRequired() {
    return switch (send(SETTINGS, request(SETTINGS).GET())) {
      case Reply.Answered answered -> AccountJson.parseSettings(answered.status(), answered.body());
      case Reply.Unanswered unanswered -> Optional.empty();
    };
  }

  public LinkAnswer startLink() {
    if (!canSendSecrets()) {
      return new LinkAnswer.Failed(AccountFailure.UNEXPECTED);
    }
    final LinkAnswer answer =
        switch (send(LINK, request(LINK).POST(HttpRequest.BodyPublishers.noBody()))) {
          case Reply.Answered answered -> AccountJson.parseLink(answered.status(), answered.body());
          case Reply.Unanswered unanswered -> new LinkAnswer.Failed(unanswered.failure());
        };
    if (answer instanceof LinkAnswer.Started started
        && !isOnSite(started.code().verificationUrlComplete())) {
      Mcbi.LOGGER.warn("mcbi.ai sent a sign-in link to another address");
      return new LinkAnswer.Failed(AccountFailure.UNEXPECTED);
    }
    return answer;
  }

  public TokenAnswer collectToken(String deviceCode) {
    if (!canSendSecrets()) {
      return new TokenAnswer.Failed(AccountFailure.UNEXPECTED);
    }
    final var body = new JsonObject();
    body.addProperty("device_code", deviceCode);
    final HttpRequest.Builder request =
        request(TOKEN)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8));
    return switch (send(TOKEN, request)) {
      case Reply.Answered answered ->
          AccountJson.parseToken(answered.status(), answered.body(), answered.retryAfter());
      case Reply.Unanswered unanswered -> new TokenAnswer.Failed(unanswered.failure());
    };
  }

  public AccountCheck checkAccount(String token) {
    if (!canSendSecrets()) {
      return new AccountCheck.Unknown();
    }
    return switch (send(ACCOUNT, withToken(request(ACCOUNT), token).GET())) {
      case Reply.Answered answered -> AccountJson.parseAccount(answered.status(), answered.body());
      case Reply.Unanswered unanswered -> new AccountCheck.Unknown();
    };
  }

  public UnlinkAnswer unlink(String token) {
    if (!canSendSecrets()) {
      return new UnlinkAnswer.Refused();
    }
    final HttpRequest.Builder request =
        withToken(request(UNLINK), token).POST(HttpRequest.BodyPublishers.noBody());
    return switch (send(UNLINK, request)) {
      case Reply.Answered answered ->
          AccountJson.parseUnlink(answered.status(), answered.retryAfter());
      case Reply.Unanswered unanswered -> new UnlinkAnswer.TryAgain(Optional.empty());
    };
  }

  public PlaceNamesAnswer namePlaces(String token, List<PlaceDetails> places) {
    if (!canSendSecrets()) {
      return new PlaceNamesAnswer.Failed();
    }
    final HttpRequest.Builder request =
        withToken(request(PLACE_NAMES), token)
            .header("Content-Type", "application/json")
            .POST(
                HttpRequest.BodyPublishers.ofString(
                    PlaceNamesJson.request(places), StandardCharsets.UTF_8));
    return switch (send(PLACE_NAMES, request, PLACE_NAMES_TIMEOUT)) {
      case Reply.Answered answered ->
          PlaceNamesJson.parse(answered.status(), answered.body(), places.size());
      case Reply.Unanswered unanswered -> new PlaceNamesAnswer.Failed();
    };
  }

  private HttpRequest.Builder request(String endpoint) {
    return site.request(site.modUri(endpoint));
  }

  private static HttpRequest.Builder withToken(HttpRequest.Builder request, String token) {
    return request.header("Authorization", "Bearer " + token);
  }

  private boolean canSendSecrets() {
    if (site.canSendSecrets()) {
      return true;
    }
    Mcbi.LOGGER.warn(
        "Not sending the MCBI token or sign-in code to {}: it is neither https nor this computer",
        site.address());
    return false;
  }

  // The player opens this link, so it must lead to mcbi.ai, or to the override address.
  private boolean isOnSite(URI url) {
    return url.getScheme().equals(site.address().getScheme())
        && url.getHost().equals(site.address().getHost())
        && port(url) == port(site.address());
  }

  private static int port(URI uri) {
    if (uri.getPort() != -1) {
      return uri.getPort();
    }
    return uri.getScheme().equals("https") ? HTTPS_PORT : HTTP_PORT;
  }

  private Reply send(String endpoint, HttpRequest.Builder request) {
    return send(endpoint, request, ANSWER_TIMEOUT);
  }

  // Never logs the request or the reply, which can hold the token or world details.
  private Reply send(String endpoint, HttpRequest.Builder request, Duration timeout) {
    final CompletableFuture<HttpResponse<String>> response =
        http.sendAsync(
            request.timeout(timeout).build(),
            HttpResponse.BodyHandlers.limiting(
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8), BODY_MAX_BYTES));
    try {
      final HttpResponse<String> answered = response.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
      return new Reply.Answered(
          answered.statusCode(), answered.body(), RetryAfter.read(answered.headers()));
    } catch (TimeoutException exception) {
      response.cancel(true);
      Mcbi.LOGGER.warn("mcbi.ai's /api/mod/{} took longer than {}", endpoint, timeout);
      return new Reply.Unanswered(AccountFailure.TIMED_OUT);
    } catch (ExecutionException exception) {
      Mcbi.LOGGER.warn(
          "Could not reach mcbi.ai's /api/mod/{}: {}",
          endpoint,
          ExceptionText.describe(exception.getCause()));
      return new Reply.Unanswered(failureFor(exception.getCause()));
    } catch (InterruptedException exception) {
      response.cancel(true);
      Thread.currentThread().interrupt();
      Mcbi.LOGGER.warn("Calling mcbi.ai's /api/mod/{} was interrupted", endpoint);
      return new Reply.Unanswered(AccountFailure.UNEXPECTED);
    }
  }

  private static AccountFailure failureFor(Throwable cause) {
    if (cause instanceof IOException exception) {
      return AccountFailure.forException(exception);
    }
    return AccountFailure.UNEXPECTED;
  }

  private sealed interface Reply {
    record Answered(int status, String body, Optional<Duration> retryAfter) implements Reply {
      // A record's own toString would print the body, which can hold the token.
      @Override
      public String toString() {
        return "Answered[status=" + status + ", body=hidden]";
      }
    }

    record Unanswered(AccountFailure failure) implements Reply {}
  }
}
