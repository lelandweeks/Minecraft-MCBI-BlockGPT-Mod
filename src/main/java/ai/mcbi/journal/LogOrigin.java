package ai.mcbi.journal;

// Who recorded the start of a world's log, as read on the computer thisDevice. firstRecorder also
// recorded the lines before the first world record. A copy of a world starts with the whole log as
// its own, so every line up to copiedEnd belongs to copier. copiedEnd is 0 when it is no copy.
public record LogOrigin(String thisDevice, String firstRecorder, long copiedEnd, String copier) {}
