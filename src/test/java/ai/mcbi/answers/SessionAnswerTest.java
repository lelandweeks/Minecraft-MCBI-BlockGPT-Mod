package ai.mcbi.answers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ai.mcbi.journal.BlockBox;
import ai.mcbi.journal.PlayedSession;
import ai.mcbi.journal.StructureSighting;
import ai.mcbi.structures.StructureNames;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class SessionAnswerTest {
  private static final Instant START = Instant.parse("2026-12-22T16:00:00Z");
  private static final Instant NOW = START.plus(Duration.ofHours(5));
  private static final StructureNames NAMES = StructureNames.load();

  @Test
  void aSessionWithNewsNamesIt() {
    final List<StructureSighting> structures =
        List.of(structure("village_plains", 5), structure("mineshaft", 1));
    final var session =
        new PlayedSession(
            "computer-1", START, START.plusSeconds(4620), 300, 214, structures, List.of(), 1, 4);

    assertEquals(
        List.of(
            text(
                "session.last",
                new ChatText.Translated(
                    "mcbi.duration.short.hours_and_minutes",
                    new ChatText.Plain(1),
                    new ChatText.Plain("12")),
                new ChatText.Translated("mcbi.time.hours", new ChatText.Plain(3))),
            text(
                "sentences",
                text("session.chunks", new ChatText.Plain(214)),
                text(
                    "session.structures",
                    new ChatText.Plain(2),
                    new ChatText.Plain("Mineshaft, Village"))),
            text(
                "sentences",
                text("session.death"),
                text("session.portal_trips", new ChatText.Plain(4)))),
        SessionAnswer.describeLast(Optional.of(session), NAMES, NOW));
  }

  @Test
  void onlyFiveKindsOfStructureAreNamed() {
    final List<StructureSighting> structures =
        Stream.of("village_plains", "mineshaft", "igloo", "monument", "stronghold", "mansion")
            .map(path -> structure(path, 1))
            .toList();
    final var session =
        new PlayedSession(
            "computer-1", START, START.plusSeconds(59), 0, 0, structures, List.of(), 0, 0);

    final var line = (ChatText.Translated) SessionAnswer.describeCurrent(session, NAMES).getLast();

    assertEquals("mcbi.answers.sentences", line.key());
    assertEquals(text("more", new ChatText.Plain(1)), line.args().getLast());
  }

  @Test
  void aLineWithNothingToReportIsLeftOut() {
    assertEquals(
        List.of(current(), text("session.portal_trip")),
        SessionAnswer.describeCurrent(session(0, 1), NAMES));
    assertEquals(
        List.of(current(), text("session.chunk")),
        SessionAnswer.describeCurrent(session(1, 0), NAMES));
    assertEquals(
        List.of(current(), text("session.nothing_new")),
        SessionAnswer.describeCurrent(session(0, 0), NAMES));
  }

  @Test
  void theFirstSessionHasNoneBeforeIt() {
    assertEquals(
        List.of(text("session.first")), SessionAnswer.describeLast(Optional.empty(), NAMES, NOW));
  }

  private static ChatText current() {
    return text("session.current", new ChatText.Translated("mcbi.duration.short.under_a_minute"));
  }

  private static PlayedSession session(int newChunks, int portalTrips) {
    return new PlayedSession(
        "computer-1",
        START,
        START.plusSeconds(59),
        0,
        newChunks,
        List.of(),
        List.of(),
        0,
        portalTrips);
  }

  private static StructureSighting structure(String path, int startChunk) {
    return new StructureSighting(
        START,
        "minecraft:" + path,
        "minecraft:overworld",
        startChunk,
        startChunk,
        new BlockBox(0, 0, 0, 1, 1, 1),
        Optional.empty());
  }

  private static ChatText text(String key, ChatText... args) {
    return new ChatText.Translated("mcbi.answers." + key, List.of(args));
  }
}
