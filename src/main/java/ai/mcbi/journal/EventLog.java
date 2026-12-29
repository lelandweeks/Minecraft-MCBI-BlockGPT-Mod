package ai.mcbi.journal;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;
import java.util.function.ObjLongConsumer;

// Reads a world's events.jsonl line by line. A log can hold tens of megabytes, so its lines are
// handed out one at a time. Journal thread only.
public final class EventLog {
  private static final byte LINE_BREAK = '\n';

  private EventLog() {}

  // Reads the whole log.
  public static LogOrigin findOrigin(Path path, String thisDevice) throws IOException {
    final var finder = new LineOwners.OriginFinder();
    if (Files.exists(path)) {
      forEachLine(readBytes(path, 0), finder::accept);
    }
    return finder.find(thisDevice);
  }

  // Hands out the lines from the byte offset from on. from is 0, or the end of a line after which
  // this computer recorded.
  public static void read(Path path, long from, LogOrigin origin, Consumer<LoggedLine> reader)
      throws IOException {
    if (Files.notExists(path)) {
      return;
    }
    final var owners =
        new LineOwners(origin, from == 0 ? origin.firstRecorder() : origin.thisDevice());
    forEachLine(readBytes(path, from), (line, end) -> reader.accept(owners.next(line, from + end)));
  }

  // False for an offset past the end of the file or inside a line, as when an older copy of the log
  // was put back.
  public static boolean isLineEnd(Path path, long offset) throws IOException {
    if (offset == 0) {
      return true;
    }
    if (Files.notExists(path) || Files.size(path) < offset) {
      return false;
    }
    try (var file = new RandomAccessFile(path.toFile(), "r")) {
      file.seek(offset - 1);
      return file.readByte() == LINE_BREAK;
    }
  }

  private static byte[] readBytes(Path path, long from) throws IOException {
    try (var file = new RandomAccessFile(path.toFile(), "r")) {
      final byte[] bytes = new byte[Math.toIntExact(file.length() - from)];
      file.seek(from);
      file.readFully(bytes);
      return bytes;
    }
  }

  private static void forEachLine(byte[] bytes, ObjLongConsumer<JsonObject> reader) {
    int start = 0;
    for (int i = 0; i < bytes.length; i++) {
      if (bytes[i] == LINE_BREAK) {
        final String line = new String(bytes, start, i - start, StandardCharsets.UTF_8);
        start = i + 1;
        reader.accept(JsonParser.parseString(line).getAsJsonObject(), start);
      }
    }
  }
}
