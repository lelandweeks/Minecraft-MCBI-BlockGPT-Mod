package ai.mcbi.journal;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

// Every session in a world's log, from any computer. current is the one being played, and
// recordingSince the time of the log's earliest line.
public record PlayedSessions(
    PlayedSession current, List<PlayedSession> others, Instant recordingSince) {
  public PlayedSessions {
    others = List.copyOf(others);
  }

  // With the current session as it stands now.
  public PlayedSessions until(Instant now, int pausedSoFar) {
    return new PlayedSessions(current.until(now, pausedSoFar), others, recordingSince);
  }

  // The one that started last.
  public Optional<PlayedSession> last() {
    return others.stream().max(Comparator.comparing(PlayedSession::start));
  }
}
