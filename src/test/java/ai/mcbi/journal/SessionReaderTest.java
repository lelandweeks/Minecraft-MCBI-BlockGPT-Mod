package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ai.mcbi.answers.SampleWorld;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The sessions of the sample world hold the facts expected.json gives for them.
class SessionReaderTest {
  private static final String THIS_DEVICE = "sample-laptop";

  @Test
  void theSessionsOfTheSampleWorld(@TempDir Path folder) throws Exception {
    for (SampleWorld.Case sample : SampleWorld.cases("session_summary")) {
      final PlayedSessions sessions = read(folder.resolve("events.jsonl"), sample.lines());
      final JsonObject facts = sample.facts();
      if (facts.has("first_session")) {
        assertTrue(sessions.last().isEmpty(), sample.name());
        continue;
      }
      final boolean isCurrent = sample.args().get("session").getAsString().equals("current");
      final PlayedSession session =
          isCurrent
              ? sessions.current().until(sample.now(), (int) sample.pausedSeconds())
              : sessions.last().orElseThrow();
      assertEquals(Instant.parse(facts.get("started").getAsString()), session.start());
      assertEquals(facts.get("played_seconds").getAsLong(), session.played().toSeconds());
      assertEquals(facts.get("new_chunks").getAsInt(), session.newChunks());
      assertEquals(facts.get("deaths").getAsInt(), session.deaths());
      assertEquals(facts.get("portal_trips").getAsInt(), session.portalTrips());
      assertEquals(facts.get("structures_found").getAsInt(), structureIds(session).size());
      assertEquals(strings(facts, "structure_ids"), structureIds(session), sample.name());
      if (facts.has("ended")) {
        assertEquals(Instant.parse(facts.get("ended").getAsString()), session.end());
      }
    }
  }

  // The rest of an earlier session, downloaded after an older copy of the log was put back.
  @Test
  void thisComputersDownloadedLinesAreNotTheSessionBeingPlayed(@TempDir Path folder)
      throws Exception {
    final String device = ",\"device_id\":\"" + THIS_DEVICE + "\"";

    final PlayedSessions sessions =
        read(
            folder.resolve("events.jsonl"),
            List.of(
                line("session_start", "2026-12-20T10:00:00Z", ""),
                line("session_start", "2026-12-18T10:00:00Z", device),
                line("session_end", "2026-12-18T11:00:00Z", device + ",\"paused_seconds\":0")));

    assertEquals(Instant.parse("2026-12-20T10:00:00Z"), sessions.current().start());
    assertEquals(Instant.parse("2026-12-18T11:00:00Z"), sessions.last().orElseThrow().end());
  }

  @Test
  void aStructureCountsOnlyInTheSessionThatFoundItFirst(@TempDir Path folder) throws Exception {
    final PlayedSessions sessions =
        read(
            folder.resolve("events.jsonl"),
            List.of(
                line("session_start", "2026-12-18T10:00:00Z", ""),
                seen("minecraft:village_plains", 5),
                located("minecraft:mineshaft", 9),
                located("#minecraft:village", 30),
                line("session_end", "2026-12-18T11:00:00Z", ",\"paused_seconds\":0"),
                line("session_start", "2026-12-20T10:00:00Z", ""),
                located("#minecraft:village", 5),
                located("minecraft:village_plains", 30),
                seen("minecraft:mineshaft", 9)));

    final PlayedSession first = sessions.last().orElseThrow();
    assertEquals(1, first.structures().size());
    assertEquals(2, first.locatedStructures().size());
    assertEquals(List.of(), sessions.current().structures());
    assertEquals(List.of(), sessions.current().locatedStructures());
  }

  private static String seen(String id, int chunk) {
    return line(
        "structure_seen",
        "2026-12-20T10:01:00Z",
        """
        ,"id":"%s","dimension":"minecraft:overworld","start_chunk":{"x":%d,"z":0},\
        "box":{"min_x":0,"min_y":0,"min_z":0,"max_x":1,"max_y":1,"max_z":1}\
        """
            .formatted(id, chunk));
  }

  private static String located(String id, int chunk) {
    return line(
        "structure_located",
        "2026-12-20T10:01:00Z",
        """
        ,"id":"%s","dimension":"minecraft:overworld","x":%d,"z":0,"source":"locate\"\
        """
            .formatted(id, chunk * 16));
  }

  private static String line(String type, String time, String fields) {
    return """
    {"schema_version":6,"data_version":200,"type":"%s","time":"%s"%s}\
    """
        .formatted(type, time, fields);
  }

  private static PlayedSessions read(Path log, List<String> lines) throws IOException {
    Files.writeString(log, String.join("\n", lines) + "\n");
    final var reader = new SessionReader();
    EventLog.read(log, 0, new LogOrigin(THIS_DEVICE, THIS_DEVICE, 0, ""), reader::accept);
    return reader.sessions(THIS_DEVICE).orElseThrow();
  }

  private static List<String> structureIds(PlayedSession session) {
    return session.structures().stream().map(StructureSighting::id).sorted().toList();
  }

  private static List<String> strings(JsonObject facts, String field) {
    final List<String> strings = new ArrayList<>();
    for (JsonElement element : facts.getAsJsonArray(field)) {
      strings.add(element.getAsString());
    }
    return strings;
  }
}
