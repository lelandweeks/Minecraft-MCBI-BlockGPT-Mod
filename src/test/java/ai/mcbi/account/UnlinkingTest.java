package ai.mcbi.account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class UnlinkingTest {
  private static final String TOKEN = "mt_Zk81-qR";
  private static final UnlinkAnswer UNLINKED = new UnlinkAnswer.Unlinked();
  private static final UnlinkAnswer NO_ANSWER = new UnlinkAnswer.TryAgain(Optional.empty());
  private static final Duration RETRY_WAIT = Duration.ofSeconds(5);

  private final FakeWaitClock clock = new FakeWaitClock();
  private final List<String> tokensSent = new ArrayList<>();

  @Test
  void succeedsOnTheSecondTry() {
    assertTrue(unlink(NO_ANSWER, UNLINKED));
    assertEquals(List.of(TOKEN, TOKEN), tokensSent);
    assertEquals(List.of(RETRY_WAIT), clock.waits());
  }

  // AccountLink shows mcbi.account.signout.unlink_failed when run is false.
  @Test
  void threeFailuresAreTheLast() {
    assertFalse(unlink(NO_ANSWER, NO_ANSWER, NO_ANSWER, UNLINKED));
    assertEquals(List.of(TOKEN, TOKEN, TOKEN), tokensSent);
    assertEquals(List.of(RETRY_WAIT, RETRY_WAIT), clock.waits());
  }

  @Test
  void aRateLimitWaitsItsRetryAfter() {
    final UnlinkAnswer rateLimited =
        AccountJson.parseUnlink(429, Optional.of(Duration.ofSeconds(30)));

    assertTrue(unlink(rateLimited, UNLINKED));
    assertEquals(List.of(Duration.ofSeconds(30)), clock.waits());
  }

  @Test
  void aRefusalIsNotTriedAgain() {
    assertFalse(unlink(new UnlinkAnswer.Refused(), UNLINKED));
    assertEquals(List.of(TOKEN), tokensSent);
  }

  private boolean unlink(UnlinkAnswer... answers) {
    final Iterator<UnlinkAnswer> next = List.of(answers).iterator();
    final var unlinking =
        new Unlinking(
            token -> {
              tokensSent.add(token);
              return next.next();
            },
            clock);
    return unlinking.run(TOKEN);
  }
}
