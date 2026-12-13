package ai.mcbi.journal;

import java.time.Instant;

// One line of a world's events.jsonl. Applying every event in order rebuilds the journal.
public sealed interface JournalEvent
    permits ChunkVisit,
        StructureSighting,
        Death,
        PortalTrip,
        ContainerContents,
        EnderChestContents {
  Instant time();
}
