package ai.mcbi.journal;

import ai.mcbi.places.PlaceName;
import java.time.Instant;

// The name BlockGPT suggested for a favorite place. The place had the most time in chunk.
public record NamedPlace(Instant time, ChunkPosition chunk, PlaceName name)
    implements JournalEvent {}
