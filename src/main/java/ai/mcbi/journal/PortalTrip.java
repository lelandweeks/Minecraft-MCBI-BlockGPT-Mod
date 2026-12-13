package ai.mcbi.journal;

import java.time.Instant;

public record PortalTrip(Instant time, Place from, Place to) implements JournalEvent {}
