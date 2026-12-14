package ai.mcbi.account;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SignInPollingTest {
  private static final Duration INTERVAL = Duration.ofSeconds(5);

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
        Optional.of(new SignInOutcome.SignedIn(credentials)),
        SignInPolling.decide(new TokenAnswer.Approved(credentials)));
  }

  @Test
  void aNetworkErrorKeepsTheInterval() {
    assertEquals(INTERVAL, SignInPolling.nextInterval(INTERVAL, failed(AccountFailure.OFFLINE)));
  }

  @Test
  void pendingKeepsTheInterval() {
    assertEquals(INTERVAL, SignInPolling.nextInterval(INTERVAL, new TokenAnswer.Pending()));
  }

  private static TokenAnswer failed(AccountFailure failure) {
    return new TokenAnswer.Failed(failure);
  }
}
