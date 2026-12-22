package ai.mcbi.ask;

import ai.mcbi.Mcbi;
import ai.mcbi.account.AccountJson;
import ai.mcbi.net.ExceptionText;
import ai.mcbi.net.RetryAfter;
import ai.mcbi.net.Site;
import ai.mcbi.net.TokenHeaders;
import ai.mcbi.share.WorldDetails;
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

  // For the first paragraph. Service p90 is 7.96 s (protocol.ts); a real question took 14.0 s; 30 s
  // is about twice that.
  private static final Duration FIRST_PARAGRAPH_TIMEOUT = Duration.ofSeconds(30);

  // Chosen: twice the first paragraph's, since the rest of the text and its pictures come after it.
  private static final Duration WHOLE_ANSWER_TIMEOUT = Duration.ofSeconds(60);

  // Chosen: a refusal is one short JSON object; anything past 4 KiB is not one.
  private static final int REFUSAL_BODY_MAX_BYTES = 4096;

  private static final int HTTP_OK = 200;
  private static final int HTTP_UNAUTHORIZED = 401;

  private final Site site;
  private final TokenHeaders headers;
  private final HttpClient http;
  private final Consumer<String> tokenRefused;

  // tokenRefused takes the token mcbi.ai refused, on the thread that asked.
  public OracleClient(Site site, TokenHeaders headers, Consumer<String> tokenRefused) {
    this.site = site;
    this.headers = headers;
    this.tokenRefused = tokenRefused;
    // Never following a redirect keeps the token and the world details from going anywhere else.
    this.http =
        HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
  }

  // For a player who is not linked. Blocks until the first paragraph or a world action arrives, or
  // the question fails.
  public AskOutcome askFirstParagraph(String question, WorldDetails details) {
    return send(
            request(question, details), new Reading(AnswerReader::read, FIRST_PARAGRAPH_TIMEOUT))
        .orElseGet(() -> new AskOutcome.Failed(Failure.REFUSED));
  }

  // For a linked player. Blocks until the answer has ended. When mcbi.ai refuses the token, asks
  // once more as a player who is not linked.
  public AskOutcome askWhole(String question, WorldDetails details, String token) {
    final HttpRequest.Builder request = headers.add(request(question, details), token);
    final Optional<AskOutcome> outcome =
        send(request, new Reading(WholeAnswerReader::read, WHOLE_ANSWER_TIMEOUT));
    if (outcome.isPresent()) {
      return outcome.get();
    }
    tokenRefused.accept(token);
    return askFirstParagraph(question, details);
  }

  // Empty when mcbi.ai answers 401, as it does to a token that no longer works.
  private Optional<AskOutcome> send(HttpRequest.Builder request, Reading reading) {
    final long startedAt = System.nanoTime();
    try {
      final HttpResponse<InputStream> response =
          http.send(
              request.timeout(reading.timeout()).build(),
              HttpResponse.BodyHandlers.ofInputStream());
      // Closing the body early closes the connection, so mcbi.ai stops writing the answer.
      try (InputStream body = response.body()) {
        if (response.statusCode() == HTTP_UNAUTHORIZED) {
          Mcbi.LOGGER.warn("mcbi.ai refused the question: {}", HTTP_UNAUTHORIZED);
          return Optional.empty();
        }
        if (response.statusCode() != HTTP_OK) {
          return Optional.of(refused(response.statusCode(), response.headers(), body));
        }
        return Optional.of(readAnswer(body, reading, System.nanoTime() - startedAt));
      }
    } catch (IOException exception) {
      Mcbi.LOGGER.warn(
          "Could not get an answer from mcbi.ai: {}", ExceptionText.describe(exception));
      return Optional.of(new AskOutcome.Failed(Failure.forException(exception)));
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      Mcbi.LOGGER.warn("Asking mcbi.ai was interrupted");
      return Optional.of(new AskOutcome.Failed(Failure.UNEXPECTED));
    }
  }

  private HttpRequest.Builder request(String question, WorldDetails details) {
    final var body = new JsonObject();
    body.addProperty("question", question);
    body.add("context", details.toJson());
    return site.request(site.oracleUri())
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
  private static AskOutcome readAnswer(InputStream body, Reading reading, long elapsedNanos)
      throws IOException {
    final Duration remaining = reading.timeout().minusNanos(elapsedNanos);
    final var hasTimedOut = new AtomicBoolean();
    final CompletableFuture<Void> deadline =
        CompletableFuture.runAsync(
            () -> closeAtDeadline(body, hasTimedOut),
            CompletableFuture.delayedExecutor(
                Math.max(0, remaining.toMillis()), TimeUnit.MILLISECONDS));
    // A closed body can read as an error or as the end of the stream, so both count as the timeout.
    try {
      final AskOutcome outcome =
          reading
              .reader()
              .read(new BufferedReader(new InputStreamReader(body, StandardCharsets.UTF_8)));
      if (hasTimedOut.get() && outcome instanceof AskOutcome.Failed) {
        throw timedOut(reading);
      }
      return outcome;
    } catch (IOException exception) {
      if (hasTimedOut.get()) {
        throw timedOut(reading);
      }
      throw exception;
    } finally {
      deadline.cancel(false);
    }
  }

  private static HttpTimeoutException timedOut(Reading reading) {
    return new HttpTimeoutException("No answer within " + reading.timeout());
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

  private interface StreamReader {
    AskOutcome read(BufferedReader stream) throws IOException;
  }

  // timeout counts from the request to the end of the reading.
  private record Reading(StreamReader reader, Duration timeout) {}
}
