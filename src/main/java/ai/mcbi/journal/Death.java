package ai.mcbi.journal;

import java.time.Instant;
import java.util.Optional;

// cause is the damage type id, such as minecraft:fall, and killer the entity type id of what dealt
// it, such as minecraft:zombie. Both are known only in single-player.
public record Death(Instant time, Place place, Optional<String> cause, Optional<String> killer)
    implements JournalEvent {}
