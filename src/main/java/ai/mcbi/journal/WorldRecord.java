package ai.mcbi.journal;

import java.time.Instant;

// deviceId is the computer that recorded the lines after this one, up to the next WorldRecord.
public record WorldRecord(Instant time, String deviceId, WorldInfo world) implements JournalEvent {}
