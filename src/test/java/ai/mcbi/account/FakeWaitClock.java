package ai.mcbi.account;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

// Time passes only by sleeping, at once.
final class FakeWaitClock implements WaitClock {
  private final List<Duration> waits = new ArrayList<>();
  private long now;

  @Override
  public long nanoTime() {
    return now;
  }

  @Override
  public boolean sleep(Duration wait) {
    waits.add(wait);
    now += wait.toNanos();
    return true;
  }

  List<Duration> waits() {
    return List.copyOf(waits);
  }
}
