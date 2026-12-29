package ai.mcbi.journal;

import java.time.Instant;

// One line of a world's events.jsonl. Applying every event in order rebuilds the journal.
public sealed interface JournalEvent
    permits ChunkLoaded,
        StructureSighting,
        LocatedStructure,
        Death,
        PortalTrip,
        PortalStar,
        ContainerContents,
        ContainerGone,
        EnderChestContents,
        ChunkTime,
        WorldRecord,
        TrailPoint,
        NamedPlace,
        SessionStart,
        SessionEnd,
        VillagerTrades,
        VillagerSighting,
        ContainerPlaced,
        ContainerFilled {
  Instant time();
}
