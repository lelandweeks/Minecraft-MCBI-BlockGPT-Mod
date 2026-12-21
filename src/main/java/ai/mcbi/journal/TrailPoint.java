package ai.mcbi.journal;

import java.time.Instant;

public record TrailPoint(Instant time, Place place) implements JournalEvent {}
