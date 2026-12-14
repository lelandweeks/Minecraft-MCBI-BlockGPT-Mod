package ai.mcbi.account;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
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
  void pendingKeepsTheInterval() {
    assertEquals(INTERVAL, SignInPolling.nextInterval(INTERVAL, new TokenAnswer.Pending()));
  }
}
