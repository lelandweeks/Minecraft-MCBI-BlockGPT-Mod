package ai.mcbi.net;

import java.net.http.HttpHeaders;
import java.time.Duration;
import java.util.Optional;

public final class RetryAfter {
  private static final String HEADER = "Retry-After";

  // Nine digits is over 31 years, and its nanoseconds still fit a long.
  private static final String WHOLE_SECONDS = "\\d{1,9}";

  private RetryAfter() {}

  // Empty unless the header is a whole number of seconds above zero; a date is empty too.
  public static Optional<Duration> read(HttpHeaders headers) {
    return headers
        .firstValue(HEADER)
        .filter(value -> value.matches(WHOLE_SECONDS))
        .map(value -> Duration.ofSeconds(Long.parseLong(value)))
        .filter(Duration::isPositive);
  }
}
