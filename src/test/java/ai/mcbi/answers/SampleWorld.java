package ai.mcbi.answers;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import ai.mcbi.journal.ItemVersions;
import ai.mcbi.journal.Journal;
import ai.mcbi.journal.JournalFile;
import ai.mcbi.journal.JournalRead;
import ai.mcbi.journal.Place;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// The sample world in src/test/resources/world-answers, whose expected facts mcbi.ai's answers are
// tested against too.
public final class SampleWorld {
  private static final ItemVersions UNCHANGED_ITEMS = new UnchangedItems();

  private SampleWorld() {}

  // One question about the sample world and the facts its answer must hold.
  public record Case(
      String name,
      List<String> lines,
      Place player,
      Instant now,
      long pausedSeconds,
      JsonObject args,
      JsonObject facts) {
    public Journal journal() {
      return assertInstanceOf(
              JournalRead.Loaded.class, JournalFile.read(Optional.empty(), lines, UNCHANGED_ITEMS))
          .journal();
    }
  }

  public static List<Case> cases(String action) {
    final List<String> lines = text("events.jsonl").lines().toList();
    final JsonObject player = object("player.json");
    final List<Case> cases = new ArrayList<>();
    for (JsonElement element : object("expected.json").getAsJsonArray("cases")) {
      final JsonObject sample = element.getAsJsonObject();
      if (sample.get("action").getAsString().equals(action)) {
        cases.add(readCase(sample, lines, player));
      }
    }
    assertFalse(cases.isEmpty(), action);
    return cases;
  }

  public static Place place(JsonObject place) {
    return new Place(
        place.get("dimension").getAsString(),
        place.get("x").getAsInt(),
        place.get("y").getAsInt(),
        place.get("z").getAsInt());
  }

  private static Case readCase(JsonObject sample, List<String> lines, JsonObject player) {
    final int lineCount = sample.has("lines") ? sample.get("lines").getAsInt() : lines.size();
    return new Case(
        sample.get("name").getAsString(),
        lines.subList(0, lineCount),
        place(first(sample, player, "player").getAsJsonObject()),
        Instant.parse(first(sample, player, "time").getAsString()),
        first(sample, player, "paused_seconds").getAsLong(),
        sample.getAsJsonObject("args"),
        sample.getAsJsonObject("facts"));
  }

  // A case names only what differs from player.json.
  private static JsonElement first(JsonObject sample, JsonObject player, String field) {
    return sample.has(field) ? sample.get(field) : player.get(field);
  }

  private static JsonObject object(String file) {
    return JsonParser.parseString(text(file)).getAsJsonObject();
  }

  private static String text(String file) {
    try (InputStream stream = SampleWorld.class.getResourceAsStream("/world-answers/" + file)) {
      return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException exception) {
      throw new UncheckedIOException(exception);
    }
  }

  private static final class UnchangedItems implements ItemVersions {
    @Override
    public int current() {
      return 5136;
    }

    @Override
    public JsonObject upgrade(JsonObject item, int dataVersion) {
      return item;
    }
  }
}
