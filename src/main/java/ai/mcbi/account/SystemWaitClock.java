package ai.mcbi.account;

import ai.mcbi.Mcbi;
import java.time.Duration;

public final class SystemWaitClock implements WaitClock {
  // Unlike the wall clock, does not jump when the system clock is changed.
  @Override
  public long nanoTime() {
    return System.nanoTime();
  }

  @Override
  public boolean sleep(Duration wait) {
    try {
      Thread.sleep(wait);
      return true;
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      Mcbi.LOGGER.warn("Waiting to ask mcbi.ai again was interrupted");
      return false;
    }
  }
}
