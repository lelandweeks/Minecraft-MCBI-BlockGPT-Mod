package ai.mcbi.journal;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

// One session as the log holds it. end is the time of its last line, and pausedSeconds is 0, when
// it ended in a crash. structures are those first seen in it.
public record PlayedSession(
    String deviceId,
    Instant start,
    Instant end,
    int pausedSeconds,
    int newChunks,
    List<StructureSighting> structures,
    List<LocatedStructure> locatedStructures,
    int deaths,
    int portalTrips) {
  public PlayedSession {
    structures = List.copyOf(structures);
    locatedStructures = List.copyOf(locatedStructures);
  }

  // The session being played, as it stands now.
  public PlayedSession until(Instant now, int pausedSoFar) {
    return new PlayedSession(
        deviceId,
        start,
        now,
        pausedSoFar,
        newChunks,
        structures,
        locatedStructures,
        deaths,
        portalTrips);
  }

  // Without paused time. A clock set back counts as no time.
  public Duration played() {
    final Duration played = Duration.between(start, end).minusSeconds(pausedSeconds);
    return played.isNegative() ? Duration.ZERO : played;
  }
}
