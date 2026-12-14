package ai.mcbi.answers;

import java.time.Duration;

public final class TimeAgo {
  private TimeAgo() {}

  // Rounded down to the largest whole unit. A time in the future, from a clock set back, is now.
  public static ChatText describe(Duration elapsed) {
    if (elapsed.toMinutes() < 1) {
      return new ChatText.Translated("mcbi.time.just_now");
    }
    if (elapsed.toHours() < 1) {
      return counted(elapsed.toMinutes(), "mcbi.time.minute", "mcbi.time.minutes");
    }
    if (elapsed.toDays() < 1) {
      return counted(elapsed.toHours(), "mcbi.time.hour", "mcbi.time.hours");
    }
    return counted(elapsed.toDays(), "mcbi.time.day", "mcbi.time.days");
  }

  private static ChatText counted(long count, String oneKey, String manyKey) {
    return count == 1
        ? new ChatText.Translated(oneKey)
        : new ChatText.Translated(manyKey, new ChatText.Plain(count));
  }
}
