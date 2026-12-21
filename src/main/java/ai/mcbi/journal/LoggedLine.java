package ai.mcbi.journal;

import com.google.gson.JsonObject;

// One line of events.jsonl. deviceId is the computer that recorded it, and end the byte offset just
// after the line's break. isMerged is whether the line was downloaded from mcbi.ai.
public record LoggedLine(JsonObject json, String deviceId, boolean isMerged, long end) {}
