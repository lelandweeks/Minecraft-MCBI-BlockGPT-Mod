package ai.mcbi.journal;

import java.time.Instant;

public record SessionStart(Instant time) implements JournalEvent {}
