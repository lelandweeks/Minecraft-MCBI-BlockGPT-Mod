package ai.mcbi.account;

import ai.mcbi.Mcbi;
import java.time.Duration;
import java.util.function.Function;

// Asks mcbi.ai to delete the token of a player who signed out. Blocks, so it never runs on the
// client thread.
public final class Unlinking {
  // Chosen: rides out a short outage without keeping the token in memory for long.
  private static final int MAX_TRIES = 3;

  // Chosen: the same 5 seconds the sign-in polling starts from.
  private static final Duration RETRY_WAIT = Duration.ofSeconds(5);

  // Takes the token.
  private final Function<String, UnlinkAnswer> unlink;
  private final WaitClock clock;

  public Unlinking(Function<String, UnlinkAnswer> unlink, WaitClock clock) {
    this.unlink = unlink;
    this.clock = clock;
  }

  // False when mcbi.ai may still hold the token after the last try.
  public boolean run(String token) {
    UnlinkAnswer answer = unlink.apply(token);
    for (int tries = 1; tries < MAX_TRIES; tries++) {
      if (!(answer instanceof UnlinkAnswer.TryAgain tryAgain)) {
        break;
      }
      if (!clock.sleep(tryAgain.retryAfter().orElse(RETRY_WAIT))) {
        return false;
      }
      answer = unlink.apply(token);
    }
    final boolean isUnlinked = answer instanceof UnlinkAnswer.Unlinked;
    if (!isUnlinked) {
      Mcbi.LOGGER.warn("Gave up asking mcbi.ai to unlink the mod");
    }
    return isUnlinked;
  }
}
