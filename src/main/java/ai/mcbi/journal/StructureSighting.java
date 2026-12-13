package ai.mcbi.journal;

import java.time.Instant;

public record StructureSighting(
    String id,
    String dimension,
    int startChunkX,
    int startChunkZ,
    BlockBox box,
    Instant firstSeen) {}
