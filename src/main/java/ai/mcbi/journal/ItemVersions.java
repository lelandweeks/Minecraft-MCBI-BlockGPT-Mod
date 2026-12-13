package ai.mcbi.journal;

import com.google.gson.JsonObject;

// The game's data version, and how to bring an item written at an older one up to it.
public interface ItemVersions {
  int current();

  JsonObject upgrade(JsonObject item, int dataVersion);
}
