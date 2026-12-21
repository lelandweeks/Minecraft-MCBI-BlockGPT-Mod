package ai.mcbi.journal;

import java.time.Instant;
import java.util.Optional;

// cause is the damage type id, such as minecraft:fall, and killer the entity type id of what dealt
// it, such as minecraft:zombie. A server may not send either.
public record Death(Instant time, Place place, Optional<String> cause, Optional<String> killer)
    implements JournalEvent {
  public Death withoutCause() {
    return new Death(time, place, Optional.empty(), Optional.empty());
  }
}
