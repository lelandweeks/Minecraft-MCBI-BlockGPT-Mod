package ai.mcbi.account;

import ai.mcbi.Mcbi;
import java.time.Duration;
import java.util.Optional;
import java.util.function.Function;

// Asks mcbi.ai for the token every interval until the player approves the code, denies it or the
// code runs out. Network errors, timeouts and rate limits do not stop it. Blocks, so it never runs
// on the client thread.
public final class SignInPolling {
  // RFC 8628, section 3.5: each slow_down adds 5 seconds to the interval. Also added to one wait
  // after a rate limit without a usable Retry-After.
  private static final Duration SLOW_DOWN_STEP = Duration.ofSeconds(5);

  // Takes the device code.
  private final Function<String, TokenAnswer> collectToken;
  private final WaitClock clock;

  public SignInPolling(Function<String, TokenAnswer> collectToken, WaitClock clock) {
    this.collectToken = collectToken;
    this.clock = clock;
  }

  public static Duration nextInterval(Duration interval, TokenAnswer answer) {
    return answer instanceof TokenAnswer.SlowDown ? interval.plus(SLOW_DOWN_STEP) : interval;
  }

  // The wait before the next try. interval is the one nextInterval gave for the same answer.
  public static Duration nextWait(Duration interval, TokenAnswer answer) {
    if (answer instanceof TokenAnswer.RateLimited rateLimited) {
      return rateLimited.retryAfter().orElse(interval.plus(SLOW_DOWN_STEP));
    }
    return interval;
  }

  // Empty while the sign-in keeps waiting.
  public static Optional<SignInOutcome> decide(TokenAnswer answer) {
    return switch (answer) {
      case TokenAnswer.Approved approved ->
          Optional.of(
              new SignInOutcome.SignedIn(approved.credentials(), approved.isWorldHistoryOn()));
      case TokenAnswer.Failed failed -> stopUnlessUnanswered(failed.failure());
      case TokenAnswer.Pending pending -> Optional.empty();
      case TokenAnswer.SlowDown slowDown -> Optional.empty();
      case TokenAnswer.RateLimited rateLimited -> Optional.empty();
    };
  }

  public SignInOutcome poll(LinkCode code) {
    final long expiresAt = clock.nanoTime() + code.expiresIn().toNanos();
    Duration interval = code.interval();
    Duration wait = interval;
    while (clock.nanoTime() + wait.toNanos() - expiresAt < 0) {
      if (!clock.sleep(wait)) {
        return new SignInOutcome.Failed(AccountFailure.UNEXPECTED);
      }
      final TokenAnswer answer = collectToken.apply(code.deviceCode());
      final Optional<SignInOutcome> outcome = decide(answer);
      if (outcome.isPresent()) {
        return outcome.get();
      }
      interval = nextInterval(interval, answer);
      wait = nextWait(interval, answer);
    }
    Mcbi.LOGGER.warn("The sign-in code ran out before it was approved");
    return new SignInOutcome.Failed(AccountFailure.EXPIRED);
  }

  private static Optional<SignInOutcome> stopUnlessUnanswered(AccountFailure failure) {
    return switch (failure) {
      case OFFLINE, TIMED_OUT -> Optional.empty();
      case EXPIRED, DENIED, RATE_LIMITED, UNEXPECTED ->
          Optional.of(new SignInOutcome.Failed(failure));
    };
  }
}
