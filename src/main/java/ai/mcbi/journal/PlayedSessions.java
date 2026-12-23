package ai.mcbi.journal;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

// Every session in a world's log, from any computer. current is the one being played.
public record PlayedSessions(PlayedSession current, List<PlayedSession> others) {
  public PlayedSessions {
    others = List.copyOf(others);
  }

  // The one that started last.
  public Optional<PlayedSession> last() {
    return others.stream().max(Comparator.comparing(PlayedSession::start));
  }
}
