package ai.mcbi.journal;

import java.time.Duration;
import java.time.Instant;

// Adds up how long the game was paused in one session. Goes by the clock a session's start and end
// are written with, so a computer that sleeps while paused counts as paused. Not thread-safe.
public final class PauseTimer {
  private Duration paused = Duration.ZERO;
  private Instant lastTick = Instant.EPOCH;
  private boolean wasPaused;

  public void start() {
    paused = Duration.ZERO;
    wasPaused = false;
  }

  public void tick(boolean isPaused, Instant now) {
    // The clock can be set back.
    if (wasPaused && now.isAfter(lastTick)) {
      paused = paused.plus(Duration.between(lastTick, now));
    }
    wasPaused = isPaused;
    lastTick = now;
  }

  public int wholeSeconds() {
    return (int) paused.toSeconds();
  }
}
