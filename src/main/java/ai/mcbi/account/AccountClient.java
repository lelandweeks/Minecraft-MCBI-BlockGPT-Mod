package ai.mcbi.account;

import ai.mcbi.Mcbi;
import ai.mcbi.net.Site;
import ai.mcbi.net.TokenHeaders;
import ai.mcbi.places.PlaceDetails;
import ai.mcbi.places.PlaceNamesAnswer;
import ai.mcbi.places.PlaceNamesJson;
import com.google.gson.JsonObject;
import java.net.URI;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

// Calls mcbi.ai's /api/mod/ endpoints. Every method blocks, so none runs on the client thread.
public final class AccountClient {
  private static final String SETTINGS = "settings";
  private static final String LINK = "link";
  private static final String TOKEN = "token";
  private static final String ACCOUNT = "account";
  private static final String UNLINK = "unlink";
  private static final String PLACE_NAMES = "places/names";

  // Chosen: longer than the 10 s a connection may take to open, so one that never opens reads as
  // offline; one small JSON object needs far less. Counts from the request to the end of the body.
  private static final Duration ANSWER_TIMEOUT = Duration.ofSeconds(15);

  // Chosen: as long as a question may take, since BlockGPT writes the names too.
  private static final Duration PLACE_NAMES_TIMEOUT = Duration.ofSeconds(30);

  // Chosen: an answer is one short JSON object, and an error page from a gateway in front of
  // mcbi.ai runs to a few KiB; 64 KiB holds either.
  private static final long BODY_MAX_BYTES = 64 * 1024;

  private static final int HTTPS_PORT = 443;
  private static final int HTTP_PORT = 80;

  private final Site site;
  private final TokenHeaders headers;
  private final ModApi api;

  public AccountClient(Site site, TokenHeaders headers) {
    this.site = site;
    this.headers = headers;
    this.api = new ModApi(site, headers);
  }

  public boolean canSendSecrets() {
    return api.canSendSecrets();
  }

  // Empty when mcbi.ai cannot be reached or its answer cannot be read.
  public Optional<Boolean> fetchLinkRequired() {
    return switch (send(SETTINGS, api.request(SETTINGS).GET())) {
      case Reply.Answered answered -> AccountJson.parseSettings(answered.status(), answered.body());
      case Reply.Unanswered unanswered -> Optional.empty();
    };
  }

  // operatingSystem is the name mcbi.ai knows it by, and names the linked mod on the account page.
  public LinkAnswer startLink(Optional<String> operatingSystem) {
    if (!api.canSendSecrets()) {
      return new LinkAnswer.Failed(AccountFailure.UNEXPECTED);
    }
    final var body = new JsonObject();
    operatingSystem.ifPresent(name -> body.addProperty("os", name));
    final LinkAnswer answer =
        switch (send(LINK, post(LINK, body))) {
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
    if (!api.canSendSecrets()) {
      return new TokenAnswer.Failed(AccountFailure.UNEXPECTED);
    }
    final var body = new JsonObject();
    body.addProperty("device_code", deviceCode);
    headers.deviceId().ifPresent(id -> body.addProperty("device_id", id));
    return switch (send(TOKEN, post(TOKEN, body))) {
      case Reply.Answered answered ->
          AccountJson.parseToken(answered.status(), answered.body(), answered.retryAfter());
      case Reply.Unanswered unanswered -> new TokenAnswer.Failed(unanswered.failure());
    };
  }

  public AccountCheck checkAccount(String token) {
    if (!api.canSendSecrets()) {
      return new AccountCheck.Unknown();
    }
    return switch (send(ACCOUNT, api.requestWithToken(ACCOUNT, token).GET())) {
      case Reply.Answered answered -> AccountJson.parseAccount(answered.status(), answered.body());
      case Reply.Unanswered unanswered -> new AccountCheck.Unknown();
    };
  }

  public UnlinkAnswer unlink(String token) {
    if (!api.canSendSecrets()) {
      return new UnlinkAnswer.Refused();
    }
    final HttpRequest.Builder request =
        api.requestWithToken(UNLINK, token).POST(HttpRequest.BodyPublishers.noBody());
    return switch (send(UNLINK, request)) {
      case Reply.Answered answered ->
          AccountJson.parseUnlink(answered.status(), answered.retryAfter());
      case Reply.Unanswered unanswered -> new UnlinkAnswer.TryAgain(Optional.empty());
    };
  }

  public PlaceNamesAnswer namePlaces(String token, List<PlaceDetails> places) {
    if (!api.canSendSecrets()) {
      return new PlaceNamesAnswer.Failed();
    }
    final HttpRequest.Builder request =
        api.requestWithToken(PLACE_NAMES, token)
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

  private HttpRequest.Builder post(String endpoint, JsonObject body) {
    return api.request(endpoint)
        .header("Content-Type", "application/json")
        .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8));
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

  private Reply send(String endpoint, HttpRequest.Builder request, Duration timeout) {
    return api.await(endpoint, api.start(request, timeout, BODY_MAX_BYTES), timeout);
  }
}
