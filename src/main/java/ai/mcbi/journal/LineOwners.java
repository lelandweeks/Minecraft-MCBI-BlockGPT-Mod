package ai.mcbi.journal;

import static ai.mcbi.net.JsonFields.stringField;

import com.google.gson.JsonObject;
import java.util.Optional;

// Tells which computer recorded each line of a world's log. A line merged in from another computer
// names it, and any other line belongs to the last world record before it.
final class LineOwners {
  private final LogOrigin origin;
  // The computer that recorded the lines up to the next world record.
  private String recorder;

  // recorder is the computer that recorded the first line handed to next.
  LineOwners(LogOrigin origin, String recorder) {
    this.origin = origin;
    this.recorder = recorder;
  }

  // Takes the lines in order. end is the byte offset after the line.
  LoggedLine next(JsonObject line, long end) {
    if (isWorldRecord(line)) {
      recorder = deviceId(line);
    }
    if (end <= origin.copiedEnd()) {
      return new LoggedLine(line, origin.copier(), false, end);
    }
    final Optional<String> named = stringField(line, "device_id");
    return new LoggedLine(
        line, named.orElse(recorder), named.isPresent() && !isWorldRecord(line), end);
  }

  private static boolean isWorldRecord(JsonObject line) {
    return stringField(line, "type").equals(Optional.of("world"));
  }

  private static String deviceId(JsonObject worldRecord) {
    return stringField(worldRecord, "device_id").orElseThrow();
  }

  // Finds the origin of a log whose lines all go through accept, in order.
  static final class OriginFinder {
    private Optional<String> firstRecorder = Optional.empty();
    private Optional<String> worldId = Optional.empty();
    private long lastEnd;
    private long copiedEnd;
    private String copier = "";

    void accept(JsonObject line, long end) {
      if (isWorldRecord(line)) {
        final Optional<String> nextWorldId = stringField(line, "world_id");
        if (firstRecorder.isEmpty()) {
          firstRecorder = Optional.of(deviceId(line));
        } else if (!worldId.equals(nextWorldId)) {
          copiedEnd = lastEnd;
          copier = deviceId(line);
        }
        worldId = nextWorldId;
      }
      lastEnd = end;
    }

    // thisDevice recorded a log that holds no world record.
    LogOrigin find(String thisDevice) {
      return new LogOrigin(thisDevice, firstRecorder.orElse(thisDevice), copiedEnd, copier);
    }
  }
}
