package ai.mcbi.yourworld;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ai.mcbi.answers.ChatText;
import ai.mcbi.answers.GameNames;
import ai.mcbi.answers.SampleWorld;
import ai.mcbi.journal.ChunkLoaded;
import ai.mcbi.journal.Death;
import ai.mcbi.journal.Journal;
import ai.mcbi.journal.JournalEvent;
import ai.mcbi.journal.Place;
import ai.mcbi.journal.PlayedSession;
import ai.mcbi.journal.PlayedSessions;
import ai.mcbi.journal.WorldInfo;
import ai.mcbi.journal.WorldKind;
import ai.mcbi.journal.WorldRecord;
import ai.mcbi.structures.StructureNames;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class YourWorldTest {
  // The page writes the day in the computer's own time zone.
  private static final Instant START =
      LocalDateTime.parse("2026-12-22T12:00:00").atZone(ZoneId.systemDefault()).toInstant();
  private static final String OVERWORLD = "minecraft:overworld";
  private static final StructureNames NAMES = StructureNames.load();
  private static final Place SPAWN = new Place(OVERWORLD, 0, 64, 0);
  // Of the sample world's 12 biomes, this game has two, and one the player has not seen.
  private static final GameFacts GAME =
      new GameFacts(
          Optional.of(SPAWN),
          Set.of("minecraft:plains", "minecraft:cherry_grove", "minecraft:pale_garden"));

  @BeforeAll
  static void loadItems() {
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
  }

  @Test
  void theGroupsOfTheSampleWorld() {
    final Journal journal = SampleWorld.cases("list_portals").getFirst().journal();

    final WorldPage page = YourWorld.describe(journal, sessions(1), NAMES, GAME);

    assertEquals(
        List.of(
            line("mcbi.dimension.label.overworld", chunks("2,477", "0.63")),
            line("mcbi.dimension.label.the_nether", chunks("150", "0.04")),
            line("mcbi.dimension.label.the_end", chunks("300", "0.08")),
            line(
                "mcbi.world.explored.farthest",
                new ChatText.Translated("mcbi.answers.blocks", new ChatText.Plain("1,357")))),
        page.explored().lines());
    assertEquals(
        List.of(
            line("mcbi.dimension.label.overworld", hours(3, "58")),
            line("mcbi.dimension.label.the_nether", minutes(20)),
            line("mcbi.dimension.label.the_end", minutes(31))),
        page.time().lines());
    assertEquals(
        List.of(
            line("mcbi.world.found.biomes", outOf(2, 3)),
            line("mcbi.world.found.structures", new ChatText.Plain(7)),
            new StatLine(new ChatText.Plain("Mineshaft"), new ChatText.Plain(3)),
            new StatLine(new ChatText.Plain("Village"), new ChatText.Plain(2))),
        page.found().lines().subList(0, 4));
    assertEquals(
        List.of(
            new StatLine(new ChatText.Plain("Fall"), new ChatText.Plain(2)),
            new StatLine(GameNames.entity("minecraft:zombie"), new ChatText.Plain(2)),
            new StatLine(new ChatText.Plain("Lava"), new ChatText.Plain(1)),
            line("mcbi.world.deaths.more_cause", new ChatText.Plain(1)),
            line("mcbi.world.deaths.in_the_nether", outOf(2, 6))),
        page.deaths().lines());
    assertEquals(
        List.of(
            new StatLine(new ChatText.Plain("Main base"), hours(2, "55")),
            new StatLine(
                new ChatText.Translated(
                    "mcbi.world.places.unnamed",
                    new ChatText.Translated(
                        "mcbi.answers.position",
                        new ChatText.Plain(1128),
                        new ChatText.Plain("~"),
                        new ChatText.Plain(648)),
                    new ChatText.Translated("mcbi.dimension.the_end")),
                minutes(31)),
            new StatLine(new ChatText.Plain("Cherry farm"), minutes(25)),
            new StatLine(new ChatText.Plain("Mine"), minutes(21))),
        page.places().lines().subList(0, 4));
    assertEquals(5, page.places().lines().size());
    assertEquals(
        line("mcbi.world.storage.containers", new ChatText.Plain(2)),
        page.storage().lines().getFirst());
  }

  @Test
  void aNewServerWorldLeavesOutWhatItCannotFill() {
    final WorldPage page =
        YourWorld.describe(
            journal(
                WorldKind.SERVER,
                new ChunkLoaded(START, "minecraft:the_nether", 0, 0, List.of("minecraft:plains")),
                new Death(START, SPAWN, Optional.of("minecraft:fall"), Optional.empty())),
            sessions(0),
            NAMES,
            GAME);

    // The spawn's dimension has no chunk, and the cause of a death on a server is not certain.
    assertEquals(
        List.of("mcbi.world.explored", "mcbi.world.found"),
        page.oneColumn().stream().map(StatGroup::headingKey).toList());
    assertEquals(1, page.explored().lines().size());
    assertEquals(List.of(page.explored()), page.leftColumn());
    assertEquals(List.of(page.found()), page.rightColumn());
  }

  @Test
  void theFarthestPointIsLeftOutUntilTheServerSendsTheSpawn() {
    final Journal journal =
        journal(WorldKind.SERVER, new ChunkLoaded(START, OVERWORLD, 40, 0, List.of()));

    final WorldPage page =
        YourWorld.describe(journal, sessions(0), NAMES, new GameFacts(Optional.empty(), Set.of()));

    assertEquals(
        List.of(
            line(
                "mcbi.dimension.label.overworld",
                new ChatText.Translated("mcbi.world.explored.chunk", new ChatText.Plain("0.01")))),
        page.explored().lines());
  }

  @Test
  void theFirstLineTellsTheSessions() {
    final Journal journal = journal(WorldKind.SINGLE_PLAYER);
    final ChatText since = new ChatText.Plain("22 Dec 2026");

    assertEquals(
        new ChatText.Translated(
            "mcbi.world.about.one_session", new ChatText.Plain("New World"), since),
        YourWorld.describe(journal, sessions(0), NAMES, GAME).about());
    assertEquals(
        new ChatText.Translated(
            "mcbi.world.about.sessions",
            new ChatText.Plain("New World"),
            since,
            new ChatText.Plain(3),
            minutes(30),
            minutes(16)),
        YourWorld.describe(journal, sessions(2), NAMES, GAME).about());
  }

  // Each other session is 10 minutes long, and the current one 30.
  private static PlayedSessions sessions(int others) {
    return new PlayedSessions(session(1800), Collections.nCopies(others, session(600)), START);
  }

  private static PlayedSession session(int seconds) {
    return new PlayedSession(
        "computer-1", START, START.plusSeconds(seconds), 0, 0, List.of(), List.of(), 0, 0);
  }

  private static Journal journal(WorldKind kind, JournalEvent... events) {
    final var journal = new Journal();
    journal.apply(
        new WorldRecord(
            START,
            "computer-1",
            new WorldInfo("world-1", kind, "New World", "26.4.1", Optional.empty())));
    List.of(events).forEach(journal::apply);
    return journal;
  }

  private static StatLine line(String labelKey, ChatText value) {
    return new StatLine(new ChatText.Translated(labelKey), value);
  }

  private static ChatText chunks(String count, String area) {
    return new ChatText.Translated(
        "mcbi.world.explored.chunks", new ChatText.Plain(count), new ChatText.Plain(area));
  }

  private static ChatText outOf(int some, int all) {
    return new ChatText.Translated(
        "mcbi.world.out_of", new ChatText.Plain(some), new ChatText.Plain(all));
  }

  private static ChatText minutes(int minutes) {
    return new ChatText.Translated("mcbi.duration.short.minutes", new ChatText.Plain(minutes));
  }

  private static ChatText hours(int hours, String minutes) {
    return new ChatText.Translated(
        "mcbi.duration.short.hours_and_minutes",
        new ChatText.Plain(hours),
        new ChatText.Plain(minutes));
  }
}
