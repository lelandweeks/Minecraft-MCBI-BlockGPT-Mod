package ai.mcbi.account;

import ai.mcbi.Mcbi;
import java.time.Duration;
import java.util.Optional;

// Asks mcbi.ai for the token every interval until the player approves the code, denies it or the
// code runs out. Network errors and timeouts do not stop it. Blocks, so it never runs on the
// client thread.
public final class SignInPolling {
  // RFC 8628, section 3.5: each slow_down adds 5 seconds to the interval.
  private static final Duration SLOW_DOWN_STEP = Duration.ofSeconds(5);

  private final AccountClient client;

  public SignInPolling(AccountClient client) {
    this.client = client;
  }

  public static Duration nextInterval(Duration interval, TokenAnswer answer) {
    return answer instanceof TokenAnswer.SlowDown ? interval.plus(SLOW_DOWN_STEP) : interval;
  }

  // Empty while the sign-in keeps waiting: still pending, asked to slow down, or no answer arrived.
  public static Optional<SignInOutcome> decide(TokenAnswer answer) {
    return switch (answer) {
      case TokenAnswer.Approved approved ->
          Optional.of(new SignInOutcome.SignedIn(approved.credentials()));
      case TokenAnswer.Failed failed -> stopUnlessUnanswered(failed.failure());
      case TokenAnswer.Pending pending -> Optional.empty();
      case TokenAnswer.SlowDown slowDown -> Optional.empty();
    };
  }

  public SignInOutcome poll(LinkCode code) {
    // nanoTime, unlike the wall clock, does not jump when the system clock is changed.
    final long expiresAt = System.nanoTime() + code.expiresIn().toNanos();
    Duration interval = code.interval();
    while (System.nanoTime() + interval.toNanos() - expiresAt < 0) {
      if (!sleep(interval)) {
        return new SignInOutcome.Failed(AccountFailure.UNEXPECTED);
      }
      final TokenAnswer answer = client.collectToken(code.deviceCode());
      final Optional<SignInOutcome> outcome = decide(answer);
      if (outcome.isPresent()) {
        return outcome.get();
      }
      interval = nextInterval(interval, answer);
    }
    Mcbi.LOGGER.warn("The sign-in code ran out before it was approved");
    return new SignInOutcome.Failed(AccountFailure.EXPIRED);
  }

  private static Optional<SignInOutcome> stopUnlessUnanswered(AccountFailure failure) {
    return switch (failure) {
      case OFFLINE, TIMED_OUT -> Optional.empty();
      case SIGNIN_OFF, EXPIRED, DENIED, RATE_LIMITED, UNEXPECTED ->
          Optional.of(new SignInOutcome.Failed(failure));
    };
  }

  // False when the thread was interrupted.
  private static boolean sleep(Duration interval) {
    try {
      Thread.sleep(interval);
      return true;
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      Mcbi.LOGGER.warn("Waiting for the sign-in was interrupted");
      return false;
    }
  }
}
