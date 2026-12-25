package ai.mcbi.portals;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ai.mcbi.answers.ChatText;
import ai.mcbi.journal.Place;
import ai.mcbi.journal.PortalStar;
import ai.mcbi.journal.PortalTrip;
import ai.mcbi.pictures.SavedPicture;
import java.nio.file.Path;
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

  private static final ChatText DAY_AGO = new ChatText.Translated("mcbi.time.day");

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
  void starredRowsComeFirstThenTheMostUsedThenTheLatestUsed() {
    assertEquals(List.of(HOME, FARM, FAR, MINE), overworlds(page(TRIPS)));
    // A star on a Nether portal belongs to the row that starts from it.
    assertEquals(
        List.of(FARM, MINE, HOME, FAR), overworlds(page(TRIPS, List.of(), List.of(MINE, FARM))));
    assertEquals(
        List.of(FAR, HOME, FARM, MINE), overworlds(page(TRIPS, List.of(), List.of(FAR_NETHER))));
  }

  @Test
  void aOneWayRowShowsTheWayBackAndTheAdvice() {
    final PortalRow mine = page(TRIPS).rows().getLast();

    assertEquals(PortalRow.Way.ONE_WAY_TO_NETHER, mine.way());
    assertEquals(
        Optional.of(
            new PortalRow.WayBack(
                HOME,
                ChatText.sentences(
                    List.of(text("place", new ChatText.Plain("Main base")), text("arrive"))))),
        mine.wayBack());
    assertEquals(Optional.of(text("used_once", DAY_AGO)), mine.details());
    assertEquals(
        Optional.of(
            new ChatText.Translated(
                "mcbi.answers.portals.build",
                new ChatText.Translated("mcbi.dimension.the_nether"),
                PortalNames.position(nether(17, 12, -15)))),
        mine.advice());
  }

  @Test
  void rowsThatShareAPortalNameEachOther() {
    final List<PortalRow> rows = page(TRIPS).rows();

    assertEquals(
        Optional.of(text("shared", PortalNames.position(MINE))), rows.getFirst().nether().shared());
    assertEquals(
        Optional.of(text("shared", new ChatText.Plain("Main base"))),
        rows.getLast().nether().shared());
    assertEquals(Optional.empty(), rows.getFirst().overworld().shared());
    assertEquals(Optional.empty(), rows.get(1).nether().shared());
  }

  @Test
  void aPortalWithoutATripBackSaysToComeBackThroughIt() {
    final PortalRow far = page(TRIPS).rows().get(2);

    assertEquals(PortalRow.Way.NOT_CONNECTED_TO_OVERWORLD, far.way());
    assertEquals(
        Optional.of(ChatText.sentences(List.of(text("used_once", DAY_AGO), text("not_back")))),
        far.details());
  }

  @Test
  void aPortalWithAPictureAndNoTripComesLastWithAnEmptySide() {
    final Place pictured = nether(300, 40, 300);
    final PortalPage page = page(TRIPS, List.of(pictured, HOME_NETHER), List.of());

    assertEquals(5, page.rows().size());
    final PortalRow row = page.rows().getLast();
    assertEquals(Optional.of(pictured), row.nether().portal());
    assertEquals(Optional.empty(), row.overworld().portal());
    assertEquals(PortalRow.Way.NOT_CONNECTED, row.way());
    assertEquals(Optional.empty(), row.details());
  }

  // The player stood a block farther along than the middle of the portal, where its picture is.
  @Test
  void aPicturedPortalKeepsItsStarOnceItIsUsed() {
    final Place pictured = overworld(105, 64, -212);
    final List<Place> starred = List.of(pictured);
    assertTrue(page(List.of(), starred, starred).rows().getFirst().star().isOn());

    final PortalPage used = page(TRIPS.subList(4, 5), starred, starred);
    assertEquals(1, used.rows().size());
    assertEquals(new PortalRow.Star(HOME, List.of(HOME)), used.rows().getFirst().star());
  }

  // As when two computers starred it at different ends.
  @Test
  void theNewestLineOfAPortalSaysWhetherItIsStarred() {
    final Place otherEnd = overworld(105, 64, -212);
    final var starred = new PortalStar(START, otherEnd, true);
    final var takenAway = new PortalStar(START.plusSeconds(1), HOME, false);

    assertFalse(home(List.of(starred, takenAway)).star().isOn());
    assertTrue(
        home(List.of(takenAway, new PortalStar(START.plusSeconds(2), otherEnd, true)))
            .star()
            .isOn());
  }

  @Test
  void ofTwoStarLinesWithTheSameTimeTheLaterInTheLogWins() {
    final var starred = new PortalStar(START, overworld(105, 64, -212), true);
    final var takenAway = new PortalStar(START, HOME, false);

    assertFalse(home(List.of(starred, takenAway)).star().isOn());
    assertTrue(home(List.of(takenAway, starred)).star().isOn());
  }

  @Test
  void aStarBelongsToTheNearestPortalWithin3Blocks() {
    assertTrue(home(List.of(new PortalStar(START, overworld(107, 64, -212), true))).star().isOn());
    assertFalse(home(List.of(new PortalStar(START, overworld(108, 64, -212), true))).star().isOn());
    assertFalse(home(List.of(new PortalStar(START, nether(104, 64, -212), true))).star().isOn());

    // Between two portals 5 blocks apart, which stay two.
    final Place other = overworld(109, 64, -212);
    final List<PortalRow> rows =
        page(List.of(), List.of(HOME, other), List.of(overworld(107, 64, -212))).rows();
    assertEquals(2, rows.size());
    assertEquals(new PortalRow.Star(other, List.of(other)), rows.getFirst().star());
    assertFalse(rows.getLast().star().isOn());
  }

  private static PortalRow home(List<PortalStar> stars) {
    return PortalPage.describe(
            PortalLinks.from(new PortalRecords(TRIPS.subList(4, 5), List.of(), stars)),
            position -> Optional.empty(),
            NOW)
        .rows()
        .getFirst();
  }

  @Test
  void theFirstLineCountsTheLinks() {
    assertEquals(
        ChatText.sentences(
            List.of(text("links", new ChatText.Plain(4)), text("elsewhere_one"), text("learned"))),
        page(TRIPS).about());
    assertEquals(
        ChatText.sentences(List.of(text("link"), text("learned"))),
        page(TRIPS.subList(0, 2)).about());
    assertEquals(text("learned"), page(List.of(), List.of(HOME), List.of()).about());
    assertTrue(page(List.of()).rows().isEmpty());
  }

  private static PortalPage page(List<PortalTrip> trips) {
    return page(trips, List.of(), List.of());
  }

  private static PortalPage page(
      List<PortalTrip> trips, List<Place> pictured, List<Place> starred) {
    final List<SavedPicture> pictures =
        pictured.stream()
            .map(portal -> new SavedPicture(portal, START, Path.of("picture.png")))
            .toList();
    final List<PortalStar> stars =
        starred.stream().map(portal -> new PortalStar(START, portal, true)).toList();
    return PortalPage.describe(
        PortalLinks.from(new PortalRecords(trips, pictures, stars)),
        position -> position.equals(HOME) ? Optional.of("Main base") : Optional.empty(),
        NOW);
  }

  private static List<Place> overworlds(PortalPage page) {
    return page.rows().stream().map(row -> row.overworld().portal().orElseThrow()).toList();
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
