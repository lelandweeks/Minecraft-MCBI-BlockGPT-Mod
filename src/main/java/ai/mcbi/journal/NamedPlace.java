package ai.mcbi.journal;

import ai.mcbi.places.PlaceName;
import java.time.Instant;

// The name BlockGPT suggested for a favorite place. chunk is the one the place had the most time
// in.
public record NamedPlace(Instant time, ChunkPosition chunk, PlaceName name)
    implements JournalEvent {}
