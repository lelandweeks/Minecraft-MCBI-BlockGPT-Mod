package ai.mcbi.journal;

import java.time.Instant;

// The player starred the portal at place, or took its star away.
public record PortalStar(Instant time, Place place, boolean isStarred) implements JournalEvent {}
