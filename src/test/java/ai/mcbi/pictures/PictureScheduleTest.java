package ai.mcbi.pictures;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ai.mcbi.journal.Place;
import ai.mcbi.journal.PortalTrip;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PictureScheduleTest {
  private static final Instant NOW = Instant.parse("2026-12-13T10:15:30Z");
  private static final Duration DAY = Duration.ofDays(1);
  private static final Place ENTERED = new Place("minecraft:overworld", 104, 64, -212);
  private static final Place ARRIVED = new Place("minecraft:the_nether", 13, 70, -27);
  private static final PortalBox OVERWORLD_PORTAL =
      new PortalBox("minecraft:overworld", 104, 64, -212, 105, 66, -212);
  private static final PortalBox NETHER_PORTAL =
      new PortalBox("minecraft:the_nether", 12, 70, -27, 13, 72, -27);

  private static final PictureSchedule.Due ON_APPROACH = new PictureSchedule.Due.OnApproach();
  private static final PictureSchedule.Due ON_ARRIVAL = new PictureSchedule.Due.OnArrival(ARRIVED);

  @Test
  void aPictureTakenOnTheWayIsSavedOnlyAfterTheTrip() {
    final var schedule = new PictureSchedule(List.of(), List.of());
    assertEquals(Optional.of(ON_APPROACH), schedule.due(OVERWORLD_PORTAL, NOW));

    schedule.held(OVERWORLD_PORTAL, NOW.minusSeconds(60));
    assertEquals(Optional.of(ON_APPROACH), schedule.due(OVERWORLD_PORTAL, NOW));
    schedule.held(OVERWORLD_PORTAL, NOW);
    assertEquals(Optional.empty(), schedule.due(OVERWORLD_PORTAL, NOW));
    assertEquals(Optional.of(OVERWORLD_PORTAL), schedule.travelled(ENTERED, ARRIVED, NOW));
    assertEquals(Optional.empty(), schedule.due(OVERWORLD_PORTAL, NOW));
    assertEquals(Optional.of(ON_ARRIVAL), schedule.due(NETHER_PORTAL, NOW));
  }

  @Test
  void aTripFromEarlierStillGetsItsPicture() {
    final var schedule =
        new PictureSchedule(List.of(new PortalTrip(NOW.minus(DAY), ENTERED, ARRIVED)), List.of());

    assertEquals(Optional.of(ON_ARRIVAL), schedule.due(NETHER_PORTAL, NOW));
    schedule.saved(ARRIVED, NOW);
    assertEquals(Optional.empty(), schedule.due(NETHER_PORTAL, NOW));
  }

  @Test
  void aHeldPictureIsDroppedWhenThePlayerLeaves() {
    final var schedule = new PictureSchedule(List.of(), List.of());
    schedule.held(OVERWORLD_PORTAL, NOW);
    assertEquals(List.of(), schedule.leave("minecraft:overworld", List.of(OVERWORLD_PORTAL)));
    // As when the player is in the Nether and the trip is not recorded yet.
    assertEquals(List.of(), schedule.leave("minecraft:the_nether", List.of()));

    assertEquals(List.of(OVERWORLD_PORTAL), schedule.leave("minecraft:overworld", List.of()));
    assertEquals(Optional.of(ON_APPROACH), schedule.due(OVERWORLD_PORTAL, NOW));
  }

  // Else the trip would save the older one in place of the newer.
  @Test
  void savingAPictureDropsAnOlderHeldOne() {
    final var schedule = new PictureSchedule(List.of(), List.of());
    schedule.held(NETHER_PORTAL, NOW);
    schedule.travelled(ENTERED, ARRIVED, NOW.plusSeconds(1));
    schedule.saved(ARRIVED, NOW.plusSeconds(2));

    assertEquals(Optional.empty(), schedule.travelled(ARRIVED, ENTERED, NOW.plusSeconds(3)));
  }

  @Test
  void aPictureLastsADay() {
    final var picture = new SavedPicture(ARRIVED, NOW, Path.of("picture.png"));
    final var schedule = new PictureSchedule(List.of(), List.of(picture));
    schedule.travelled(ENTERED, ARRIVED, NOW.plusSeconds(1));

    assertEquals(Optional.empty(), schedule.due(NETHER_PORTAL, NOW.plus(DAY).minusSeconds(1)));
    assertEquals(Optional.of(ON_ARRIVAL), schedule.due(NETHER_PORTAL, NOW.plus(DAY)));
  }
}
