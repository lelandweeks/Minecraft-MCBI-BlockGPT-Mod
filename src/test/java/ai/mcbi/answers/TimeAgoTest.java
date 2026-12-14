package ai.mcbi.answers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class TimeAgoTest {
  @Test
  void underAMinuteIsJustNow() {
    assertEquals(
        new ChatText.Translated("mcbi.time.just_now"), TimeAgo.describe(Duration.ofSeconds(59)));
  }

  @Test
  void aTimeInTheFutureIsJustNow() {
    assertEquals(
        new ChatText.Translated("mcbi.time.just_now"), TimeAgo.describe(Duration.ofHours(-3)));
  }

  @Test
  void countsTheLargestWholeUnit() {
    assertEquals(
        new ChatText.Translated("mcbi.time.minute"), TimeAgo.describe(Duration.ofSeconds(119)));
    assertEquals(counted("mcbi.time.minutes", 59), TimeAgo.describe(Duration.ofMinutes(59)));
    assertEquals(
        new ChatText.Translated("mcbi.time.hour"), TimeAgo.describe(Duration.ofMinutes(60)));
    assertEquals(
        counted("mcbi.time.hours", 23), TimeAgo.describe(Duration.ofMinutes(23 * 60 + 59)));
    assertEquals(new ChatText.Translated("mcbi.time.day"), TimeAgo.describe(Duration.ofHours(47)));
    assertEquals(counted("mcbi.time.days", 400), TimeAgo.describe(Duration.ofDays(400)));
  }

  private static ChatText counted(String key, long count) {
    return new ChatText.Translated(key, new ChatText.Plain(count));
  }
}
