package ai.mcbi.journal;

import java.time.Instant;

public record StructureSighting(
    Instant time, String id, String dimension, int startChunkX, int startChunkZ, BlockBox box)
    implements JournalEvent {}
