package ai.mcbi.journal;

import java.time.Instant;

public record Death(Instant time, Place place) implements JournalEvent {}
