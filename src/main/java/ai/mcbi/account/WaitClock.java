package ai.mcbi.account;

import java.time.Duration;

// The time that waits between requests are measured in. Tests replace it to run without waiting.
public interface WaitClock {
  // Comparable only with other values from the same clock, as System.nanoTime is.
  long nanoTime();

  // False when the thread was interrupted.
  boolean sleep(Duration wait);
}
