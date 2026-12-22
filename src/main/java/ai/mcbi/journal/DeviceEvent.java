package ai.mcbi.journal;

// deviceId is the computer that recorded the event.
public record DeviceEvent(String deviceId, JournalEvent event) {}
