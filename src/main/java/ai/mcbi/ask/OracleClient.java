package ai.mcbi.ask;

import ai.mcbi.Mcbi;
import ai.mcbi.account.AccountJson;
import ai.mcbi.net.ExceptionText;
import ai.mcbi.net.RetryAfter;
import ai.mcbi.net.Site;
import ai.mcbi.share.SharedDetails;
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
import java.util.function.Consumer;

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

  private final Site site;
  private final HttpClient http;
  private final Consumer<String> tokenRefused;

  // tokenRefused takes the token mcbi.ai refused, on the thread that asked.
  public OracleClient(Site site, Consumer<String> tokenRefused) {
    this.site = site;
    this.tokenRefused = tokenRefused;
    // Never following a redirect keeps the token and the world details from going anywhere else.
    this.http =
        HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
  }

  // Blocks until the first paragraph or a world action arrives, or the question fails. When
  // mcbi.ai refuses the token, asks once more without it or the details.
  public AskOutcome ask(String question, Optional<SharedDetails> shared) {
    if (shared.isEmpty()) {
      return send(plainRequest(question));
    }
    final AskOutcome outcome = send(sharedRequest(question, shared.get()));
    if (!isUnauthorized(outcome)) {
      return outcome;
    }
    tokenRefused.accept(shared.get().token());
    return send(plainRequest(question));
  }

  private static boolean isUnauthorized(AskOutcome outcome) {
    return outcome instanceof AskOutcome.Failed failed
        && failed.failure() == Failure.SIGN_IN_REQUIRED;
  }

  private AskOutcome send(HttpRequest request) {
    final long startedAt = System.nanoTime();
    try {
      final HttpResponse<InputStream> response =
          http.send(request, HttpResponse.BodyHandlers.ofInputStream());
      // Closing the body early closes the connection, so mcbi.ai stops writing the answer.
      try (InputStream body = response.body()) {
        if (response.statusCode() != HTTP_OK) {
          return refused(response.statusCode(), response.headers(), body);
        }
        return readAnswer(body, ANSWER_TIMEOUT.minusNanos(System.nanoTime() - startedAt));
      }
    } catch (IOException exception) {
      Mcbi.LOGGER.warn(
          "Could not get an answer from mcbi.ai: {}", ExceptionText.describe(exception));
      return new AskOutcome.Failed(Failure.forException(exception));
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      Mcbi.LOGGER.warn("Asking mcbi.ai was interrupted");
      return new AskOutcome.Failed(Failure.UNEXPECTED);
    }
  }

  private HttpRequest plainRequest(String question) {
    final var body = new JsonObject();
    body.addProperty("question", question);
    return request(body).build();
  }

  private HttpRequest sharedRequest(String question, SharedDetails shared) {
    final var body = new JsonObject();
    body.addProperty("question", question);
    body.add("context", shared.details().toJson());
    return request(body).header("Authorization", "Bearer " + shared.token()).build();
  }

  private HttpRequest.Builder request(JsonObject body) {
    return site.request(site.oracleUri())
        .timeout(ANSWER_TIMEOUT)
        .header("Content-Type", "application/json")
        .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8));
  }

  private static AskOutcome refused(int status, HttpHeaders headers, InputStream body)
      throws IOException {
    final String text = new String(body.readNBytes(REFUSAL_BODY_MAX_BYTES), StandardCharsets.UTF_8);
    final Optional<String> code = OracleJson.parseErrorCode(text);
    Mcbi.LOGGER.warn("mcbi.ai refused the question: {} {}", status, AccountJson.errorName(text));
    return new AskOutcome.Failed(Failure.forRefusal(status, code), RetryAfter.read(headers));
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
