package ai.mcbi.journal;

import java.time.Instant;

// Missing after a session that ended in a crash.
public record SessionEnd(Instant time, int pausedSeconds) implements JournalEvent {}
