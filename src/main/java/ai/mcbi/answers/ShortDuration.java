package ai.mcbi.answers;

import java.time.Duration;

// Durations in a few characters, rounded down.
public final class ShortDuration {
  private ShortDuration() {}

  // "1 h 05 min", "48 min" or "less than 1 min".
  public static ChatText describe(Duration duration) {
    if (duration.toMinutes() < 1) {
      return new ChatText.Translated("mcbi.duration.short.under_a_minute");
    }
    if (duration.toHours() < 1) {
      return new ChatText.Translated(
          "mcbi.duration.short.minutes", new ChatText.Plain(duration.toMinutes()));
    }
    return new ChatText.Translated(
        "mcbi.duration.short.hours_and_minutes",
        new ChatText.Plain(duration.toHours()),
        new ChatText.Plain("%02d".formatted(duration.toMinutesPart())));
  }

  // "4 min 10 s" or "10 s".
  public static ChatText describeSeconds(Duration duration) {
    final var seconds = new ChatText.Plain(duration.toSecondsPart());
    if (duration.toMinutes() < 1) {
      return new ChatText.Translated("mcbi.duration.short.seconds", seconds);
    }
    return new ChatText.Translated(
        "mcbi.duration.short.minutes_and_seconds",
        new ChatText.Plain(duration.toMinutes()),
        seconds);
  }
}
