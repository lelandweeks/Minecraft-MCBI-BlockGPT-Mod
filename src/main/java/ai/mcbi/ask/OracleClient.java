package ai.mcbi.ask;

import ai.mcbi.Mcbi;
import ai.mcbi.net.Site;
import com.google.gson.JsonObject;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public final class OracleClient {
  // QUESTION_MAX_CHARS in packages/oracle-core/src/protocol.ts.
  public static final int QUESTION_MAX_CHARS = 1000;

  // Chosen: Cloudflare connections open in well under a second; 10 s allows a slow network.
  private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);

  // Service p90 is 7.96 s (protocol.ts); a real question took 14.0 s; 30 s is about twice that.
  private static final Duration ANSWER_TIMEOUT = Duration.ofSeconds(30);

  // Chosen: a refusal is one short JSON object; anything past 4 KiB is not one.
  private static final int REFUSAL_BODY_MAX_BYTES = 4096;

  private static final int HTTP_OK = 200;
  // Retry-After as whole seconds, the only form the route sends.
  private static final String RETRY_AFTER_SECONDS = "\\d{1,9}";

  private final Site site;
  private final HttpClient http;

  public OracleClient(Site site) {
    this.site = site;
    this.http = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
  }

  // Blocks until the first paragraph or a world action arrives, or the question fails.
  public AskOutcome ask(String question) {
    final long startedAt = System.nanoTime();
    try {
      final HttpResponse<InputStream> response =
          http.send(request(question), HttpResponse.BodyHandlers.ofInputStream());
      // Closing the body early closes the connection, so mcbi.ai stops writing the answer.
      try (InputStream body = response.body()) {
        if (response.statusCode() != HTTP_OK) {
          return refused(response.statusCode(), response.headers(), body);
        }
        return readAnswer(body, ANSWER_TIMEOUT.minusNanos(System.nanoTime() - startedAt));
      }
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not get an answer from mcbi.ai: {}", exception.toString());
      return new AskOutcome.Failed(Failure.forException(exception));
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      Mcbi.LOGGER.warn("Asking mcbi.ai was interrupted");
      return new AskOutcome.Failed(Failure.UNEXPECTED);
    }
  }

  private HttpRequest request(String question) {
    final var body = new JsonObject();
    body.addProperty("question", question);
    return HttpRequest.newBuilder(site.oracleUri())
        .timeout(ANSWER_TIMEOUT)
        .header("Content-Type", "application/json")
        .header("User-Agent", site.userAgent())
        .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
        .build();
  }

  private static AskOutcome refused(int status, HttpHeaders headers, InputStream body)
      throws IOException {
    final String text = new String(body.readNBytes(REFUSAL_BODY_MAX_BYTES), StandardCharsets.UTF_8);
    final Optional<String> code = OracleJson.parseErrorCode(text);
    Mcbi.LOGGER.warn("mcbi.ai refused the question: {} {}", status, code.orElse("(no error code)"));
    final Optional<Duration> retryAfter =
        headers
            .firstValue("Retry-After")
            .filter(value -> value.matches(RETRY_AFTER_SECONDS))
            .map(value -> Duration.ofSeconds(Long.parseLong(value)));
    return new AskOutcome.Failed(Failure.forRefusal(status, code), retryAfter);
  }

  // The request timeout ends at the headers, so another thread closes the body at the deadline.
  private static AskOutcome readAnswer(InputStream body, Duration remaining) throws IOException {
    final var hasTimedOut = new AtomicBoolean();
    final CompletableFuture<Void> deadline =
        CompletableFuture.runAsync(
            () -> closeAtDeadline(body, hasTimedOut),
            CompletableFuture.delayedExecutor(
                Math.max(0, remaining.toMillis()), TimeUnit.MILLISECONDS));
    // A closed body can read as an error or as the end of the stream, so both count as the timeout.
    try {
      final AskOutcome outcome =
          AnswerReader.read(
              new BufferedReader(new InputStreamReader(body, StandardCharsets.UTF_8)));
      if (hasTimedOut.get() && outcome instanceof AskOutcome.Failed) {
        throw timeout();
      }
      return outcome;
    } catch (IOException exception) {
      if (hasTimedOut.get()) {
        throw timeout();
      }
      throw exception;
    } finally {
      deadline.cancel(false);
    }
  }

  private static HttpTimeoutException timeout() {
    return new HttpTimeoutException("No answer within " + ANSWER_TIMEOUT);
  }

  private static void closeAtDeadline(InputStream body, AtomicBoolean hasTimedOut) {
    hasTimedOut.set(true);
    try {
      body.close();
    } catch (IOException exception) {
      Mcbi.LOGGER.warn(
          "Could not close the answer stream at its deadline: {}", exception.toString());
    }
  }
}
