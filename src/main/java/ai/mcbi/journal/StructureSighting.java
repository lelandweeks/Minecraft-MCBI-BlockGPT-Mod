package ai.mcbi.journal;

import java.time.Instant;
import java.util.Optional;

// hasShip is present only on an End City, and missing on one recorded before ships were recorded.
public record StructureSighting(
    Instant time,
    String id,
    String dimension,
    int startChunkX,
    int startChunkZ,
    BlockBox box,
    Optional<Boolean> hasShip)
    implements JournalEvent {}
