package ai.mcbi.sync;

import ai.mcbi.journal.EventLog;
import ai.mcbi.journal.JournalFile;
import ai.mcbi.journal.JournalStore;
import ai.mcbi.journal.LogOrigin;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

// The lines this computer recorded after the byte offset start that may be sent. ends holds the
// offset after each of them, oldest first, and batch the first ones, for one request. end is the
// end of the log.
public record PendingLines(List<Long> ends, List<JsonObject> batch, long start, long end) {
  public PendingLines {
    ends = List.copyOf(ends);
    batch = List.copyOf(batch);
  }

  // The batch takes lines up to maxBytes, and at least one, so a long line is not stuck. Journal
  // thread only.
  public static PendingLines read(Path folder, long start, LogOrigin origin, long maxBytes)
      throws IOException {
    final var collected = new Collected(start);
    EventLog.read(
        folder.resolve(JournalStore.EVENTS_FILE),
        start,
        origin,
        line -> {
          if (line.deviceId().equals(origin.thisDevice()) && !line.isMerged()) {
            JournalFile.syncedLine(line.json())
                .ifPresent(synced -> collected.add(synced, line.end(), maxBytes));
          }
          collected.end = line.end();
        });
    return new PendingLines(collected.ends, collected.batch, start, collected.end);
  }

  public boolean isWholeInBatch() {
    return batch.size() == ends.size();
  }

  // The offset just after the first count lines. Past the last one it is the end of the log.
  public long endAfter(int count) {
    if (count == 0) {
      return start;
    }
    return count >= ends.size() ? end : ends.get(count - 1);
  }

  private static final class Collected {
    private final List<Long> ends = new ArrayList<>();
    private final List<JsonObject> batch = new ArrayList<>();
    private long batchBytes;
    private long end;

    private Collected(long start) {
      this.end = start;
    }

    private void add(JsonObject line, long lineEnd, long maxBytes) {
      batchBytes += line.toString().length() + 1;
      if (batch.isEmpty() || batchBytes <= maxBytes) {
        // A copied world's log can name the computers of the world it was copied from.
        line.remove("device_id");
        batch.add(line);
      }
      ends.add(lineEnd);
    }
  }
}
