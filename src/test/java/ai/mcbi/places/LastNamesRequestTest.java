package ai.mcbi.places;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LastNamesRequestTest {
  private static final Instant NOW = Instant.parse("2026-12-13T10:15:30Z");
  private static final Duration DAY = Duration.ofHours(24);

  @TempDir Path folder;

  @Test
  void aRequestIsDueOnlyOver24HoursAfterTheLast() {
    assertTrue(LastNamesRequest.isLongEnoughAgo(folder, NOW));

    assertTrue(LastNamesRequest.save(folder, NOW));

    assertFalse(LastNamesRequest.isLongEnoughAgo(folder, NOW.plus(DAY)));
    assertTrue(LastNamesRequest.isLongEnoughAgo(folder, NOW.plus(DAY).plusSeconds(1)));
  }

  @Test
  void aFileTheDiskCannotReadIsNotTakenForNoRequest() throws IOException {
    Files.createDirectory(folder.resolve(LastNamesRequest.NAME));

    assertFalse(LastNamesRequest.isLongEnoughAgo(folder, NOW));
  }
}
