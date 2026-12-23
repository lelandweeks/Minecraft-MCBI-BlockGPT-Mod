package ai.mcbi.portals;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ai.mcbi.answers.ChatText;
import ai.mcbi.journal.Place;
import ai.mcbi.journal.PortalTrip;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PortalPageTest {
  private static final Instant START = Instant.parse("2026-12-20T12:00:00Z");
  private static final Instant NOW = Instant.parse("2026-12-22T12:00:00Z");
  private static final Place HOME = overworld(104, 64, -212);
  private static final Place HOME_NETHER = nether(13, 70, -27);
  private static final Place MINE = overworld(140, 12, -120);
  private static final Place FARM = overworld(620, 71, 410);
  private static final Place FARM_NETHER = nether(78, 54, 51);
  private static final Place FAR = overworld(-1312, 68, 944);
  private static final Place FAR_NETHER = nether(-164, 61, 118);

  // Home and back, the mine out and home, the farm out and back, and out of the Nether far away.
  private static final List<PortalTrip> TRIPS =
      List.of(
          trip(1, FARM, FARM_NETHER),
          trip(2, FARM_NETHER, FARM),
          trip(3, MINE, HOME_NETHER),
          trip(4, HOME_NETHER, HOME),
          trip(5, HOME, HOME_NETHER),
          trip(6, FAR_NETHER, FAR));

  @Test
  void linksThatComeBackElsewhereComeFirstThenTheLatestUsed() {
    final PortalPage page = page(TRIPS);

    assertEquals(
        List.of(MINE, FAR, HOME, FARM), page.rows().stream().map(PortalRow::overworld).toList());
    assertEquals(
        List.of(
            PortalRow.Way.ONE_WAY_TO_NETHER,
            PortalRow.Way.NOT_KNOWN_TO_OVERWORLD,
            PortalRow.Way.BOTH_WAYS,
            PortalRow.Way.BOTH_WAYS),
        page.rows().stream().map(PortalRow::way).toList());
    assertEquals(
        ChatText.sentences(
            List.of(text("links", new ChatText.Plain(4)), text("elsewhere_one"), text("learned"))),
        page.about());
  }

  @Test
  void theTextUnderALinkNamesThePlacesAndGivesTheAdvice() {
    final List<PortalRow> rows = page(TRIPS).rows();
    final ChatText daysAgo = new ChatText.Translated("mcbi.time.day");

    assertEquals(
        ChatText.sentences(
            List.of(
                text("used_once", daysAgo),
                text(
                    "arrive_named",
                    new ChatText.Translated(
                        "mcbi.answers.position",
                        new ChatText.Plain(104),
                        new ChatText.Plain(64),
                        new ChatText.Plain(-212)),
                    new ChatText.Plain("Main base")))),
        rows.getFirst().details());
    assertEquals(
        Optional.of(PortalLinksAnswer.buildAdvice(nether(17, 12, -15))), rows.getFirst().advice());
    assertEquals(
        ChatText.sentences(List.of(text("used_once", daysAgo), text("not_back"))),
        rows.get(1).details());
    assertEquals(
        ChatText.sentences(
            List.of(
                text("place", new ChatText.Plain("Main base")),
                text("used_times", new ChatText.Plain(2), daysAgo))),
        rows.get(2).details());
    assertTrue(rows.subList(1, 4).stream().allMatch(row -> row.advice().isEmpty()));
  }

  @Test
  void withoutALinkThatComesBackElsewhereTheFirstLineLeavesItOut() {
    assertEquals(
        ChatText.sentences(List.of(text("link"), text("learned"))),
        page(TRIPS.subList(0, 2)).about());
    assertTrue(page(List.of()).rows().isEmpty());
  }

  private static PortalPage page(List<PortalTrip> trips) {
    return PortalPage.describe(
        PortalLinks.from(trips),
        position -> position.equals(HOME) ? Optional.of("Main base") : Optional.empty(),
        NOW);
  }

  private static PortalTrip trip(int hour, Place from, Place to) {
    return new PortalTrip(START.plusSeconds(hour * 3600L), from, to);
  }

  private static Place overworld(int x, int y, int z) {
    return new Place("minecraft:overworld", x, y, z);
  }

  private static Place nether(int x, int y, int z) {
    return new Place("minecraft:the_nether", x, y, z);
  }

  private static ChatText text(String key, ChatText... args) {
    return new ChatText.Translated("mcbi.portals." + key, List.of(args));
  }
}
