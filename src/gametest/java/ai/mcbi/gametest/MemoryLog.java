package ai.mcbi.gametest;

import ai.mcbi.journal.JournalStore;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

// A single-player world's events.jsonl, described in docs/journal-format.md.
record MemoryLog(Path folder) {
  // Chosen: four times the 5 s after which JournalStore writes what it has recorded.
  private static final int WRITE_TIMEOUT_TICKS = 4 * 5 * 20;

  static MemoryLog in(Path save) {
    return new MemoryLog(save.resolve("mcbi").resolve("journal"));
  }

  void waitForTypes(ClientGameTestContext context, Set<String> types) {
    try {
      context.waitFor(client -> writtenTypes().containsAll(types), WRITE_TIMEOUT_TICKS);
    } catch (AssertionError error) {
      throw new AssertionError("The log holds " + writtenTypes() + ", not all of " + types, error);
    }
  }

  // Whole lines only: the mod may be writing the last one.
  List<JsonObject> lines() {
    final Path log = folder.resolve(JournalStore.EVENTS_FILE);
    if (Files.notExists(log)) {
      return List.of();
    }
    try {
      final String text = Files.readString(log);
      return text.substring(0, text.lastIndexOf('\n') + 1)
          .lines()
          .map(line -> JsonParser.parseString(line).getAsJsonObject())
          .toList();
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not read the world memory", exception);
    }
  }

  static String type(JsonObject line) {
    return line.get("type").getAsString();
  }

  private Set<String> writtenTypes() {
    return lines().stream().map(MemoryLog::type).collect(Collectors.toSet());
  }
}
