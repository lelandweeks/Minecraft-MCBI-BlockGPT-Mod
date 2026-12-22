package ai.mcbi.account;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ai.mcbi.net.RetryAfter;
import java.net.URI;
import java.net.http.HttpHeaders;
import java.time.Duration;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SignInPollingTest {
  private static final Duration INTERVAL = Duration.ofSeconds(5);
  private static final LinkCode CODE =
      new LinkCode(
          "dc_7Qx-9fLm2pV",
          "ABCD-EFGH",
          URI.create("https://mcbi.ai/link?code=ABCD-EFGH"),
          Duration.ofMinutes(10),
          INTERVAL);
  private static final String RATE_LIMITED = "{\"error\": \"rate-limited\"}";
  private static final Answer PENDING =
      new Answer(400, "{\"error\": \"authorization_pending\"}", Optional.empty());
  private static final Answer APPROVED =
      new Answer(200, "{\"token\": \"mt_Zk81-qR\", \"handle\": \"steve\"}", Optional.empty());
  private static final SignInOutcome SIGNED_IN =
      new SignInOutcome.SignedIn(new Credentials("mt_Zk81-qR", "steve"), false);

  private FakeWaitClock clock = new FakeWaitClock();

  @Test
  void slowDownAddsFiveSeconds() {
    assertEquals(
        Duration.ofSeconds(10), SignInPolling.nextInterval(INTERVAL, new TokenAnswer.SlowDown()));
  }

  @Test
  void eachSlowDownAddsFiveMore() {
    final Duration once = SignInPolling.nextInterval(INTERVAL, new TokenAnswer.SlowDown());
    assertEquals(
        Duration.ofSeconds(15), SignInPolling.nextInterval(once, new TokenAnswer.SlowDown()));
  }

  @Test
  void keepsWaitingWhilePendingOrSlowedDown() {
    assertEquals(Optional.empty(), SignInPolling.decide(new TokenAnswer.Pending()));
    assertEquals(Optional.empty(), SignInPolling.decide(new TokenAnswer.SlowDown()));
  }

  @Test
  void keepsWaitingThroughNetworkErrorsAndTimeouts() {
    assertEquals(Optional.empty(), SignInPolling.decide(failed(AccountFailure.OFFLINE)));
    assertEquals(Optional.empty(), SignInPolling.decide(failed(AccountFailure.TIMED_OUT)));
  }

  @Test
  void stopsAtOnceOnExpiredDeniedOrUnreadable() {
    for (AccountFailure failure :
        new AccountFailure[] {
          AccountFailure.EXPIRED, AccountFailure.DENIED, AccountFailure.UNEXPECTED
        }) {
      assertEquals(
          Optional.of(new SignInOutcome.Failed(failure)), SignInPolling.decide(failed(failure)));
    }
  }

  @Test
  void stopsWhenApproved() {
    final var credentials = new Credentials("mt_Zk81-qR", "steve");
    assertEquals(
        Optional.of(new SignInOutcome.SignedIn(credentials, true)),
        SignInPolling.decide(new TokenAnswer.Approved(credentials, true)));
  }

  @Test
  void aNetworkErrorKeepsTheInterval() {
    assertEquals(INTERVAL, SignInPolling.nextInterval(INTERVAL, failed(AccountFailure.OFFLINE)));
  }

  @Test
  void pendingKeepsTheInterval() {
    assertEquals(INTERVAL, SignInPolling.nextInterval(INTERVAL, new TokenAnswer.Pending()));
  }

  @Test
  void aRateLimitWaitsItsRetryAfter() {
    final SignInOutcome outcome = poll(rateLimited("30"), APPROVED);

    assertEquals(SIGNED_IN, outcome);
    assertEquals(List.of(INTERVAL, Duration.ofSeconds(30)), clock.waits());
  }

  @Test
  void aRateLimitWithoutRetryAfterWaitsFiveSecondsMoreOnce() {
    final SignInOutcome outcome =
        poll(new Answer(429, RATE_LIMITED, Optional.empty()), PENDING, APPROVED);

    assertEquals(SIGNED_IN, outcome);
    assertEquals(List.of(INTERVAL, Duration.ofSeconds(10), INTERVAL), clock.waits());
  }

  @Test
  void aRetryAfterThatIsNotAWholeNumberAboveZeroIsIgnored() {
    for (String retryAfter :
        List.of("Wed, 21 Oct 2026 07:28:00 GMT", "2.5", "0", "-3", "soon", "")) {
      clock = new FakeWaitClock();

      assertEquals(SIGNED_IN, poll(rateLimited(retryAfter), APPROVED), retryAfter);
      assertEquals(List.of(INTERVAL, Duration.ofSeconds(10)), clock.waits(), retryAfter);
    }
  }

  @Test
  void aRetryAfterLongerThanTheTimeLeftEndsTheCodeWithoutWaiting() {
    final SignInOutcome outcome = poll(rateLimited("600"), APPROVED);

    assertEquals(new SignInOutcome.Failed(AccountFailure.EXPIRED), outcome);
    assertEquals(List.of(INTERVAL), clock.waits());
  }

  // The site keeps the token until it is collected, so the poll after the limit still gets it.
  @Test
  void aRateLimitAfterTheApprovalStillSignsIn() {
    final SignInOutcome outcome = poll(PENDING, PENDING, rateLimited("20"), APPROVED);

    assertEquals(SIGNED_IN, outcome);
    assertEquals(List.of(INTERVAL, INTERVAL, INTERVAL, Duration.ofSeconds(20)), clock.waits());
  }

  // Each answer goes through the same reading as one from mcbi.ai.
  private SignInOutcome poll(Answer... answers) {
    final Iterator<Answer> next = List.of(answers).iterator();
    return new SignInPolling(deviceCode -> next.next().read(), clock).poll(CODE);
  }

  private static Answer rateLimited(String retryAfter) {
    return new Answer(429, RATE_LIMITED, Optional.of(retryAfter));
  }

  private static TokenAnswer failed(AccountFailure failure) {
    return new TokenAnswer.Failed(failure);
  }

  private record Answer(int status, String body, Optional<String> retryAfter) {
    TokenAnswer read() {
      final Map<String, List<String>> headers =
          retryAfter.map(value -> Map.of("retry-after", List.of(value))).orElse(Map.of());
      return AccountJson.parseToken(
          status, body, RetryAfter.read(HttpHeaders.of(headers, (name, value) -> true)));
    }
  }
}
