package ai.mcbi.account;

import ai.mcbi.Mcbi;
import ai.mcbi.net.ExceptionText;
import ai.mcbi.net.LimitedBody;
import ai.mcbi.net.RetryAfter;
import ai.mcbi.net.Site;
import ai.mcbi.net.TokenHeaders;
import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

// Sends requests to mcbi.ai's /api/mod/ endpoints. Never logs a request or a reply, which can hold
// the token or world details.
public final class ModApi {
  // Chosen: Cloudflare connections open in well under a second; 10 s allows a slow network.
  private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);

  private final Site site;
  private final TokenHeaders headers;
  private final HttpClient http;

  public ModApi(Site site, TokenHeaders headers) {
    this.site = site;
    this.headers = headers;
    // Never following a redirect keeps the token from going to any other address.
    this.http =
        HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
  }

  public HttpRequest.Builder request(String endpoint) {
    return site.request(site.modUri(endpoint));
  }

  public HttpRequest.Builder requestWithToken(String endpoint, String token) {
    return headers.add(request(endpoint), token);
  }

  public boolean canSendSecrets() {
    if (site.canSendSecrets()) {
      return true;
    }
    Mcbi.LOGGER.warn(
        "Not sending the MCBI token or sign-in code to {}: it is neither https nor this computer",
        site.address());
    return false;
  }

  // Cancelling the future stops the request.
  public CompletableFuture<HttpResponse<String>> start(
      HttpRequest.Builder request, Duration timeout, long bodyMaxBytes) {
    return http.sendAsync(request.timeout(timeout).build(), LimitedBody.text(bodyMaxBytes));
  }

  // endpoint is only for the log. timeout counts to the end of the body, unlike the request's own.
  public Reply await(
      String endpoint, CompletableFuture<HttpResponse<String>> response, Duration timeout) {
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
    } catch (CancellationException exception) {
      Mcbi.LOGGER.info("Stopped the request to mcbi.ai's /api/mod/{}", endpoint);
      return new Reply.Unanswered(AccountFailure.UNEXPECTED);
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
}
