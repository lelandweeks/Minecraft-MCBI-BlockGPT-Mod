package ai.mcbi.share;

import com.google.gson.JsonObject;

public record ItemCount(String id, long count) {
  public JsonObject toJson() {
    final var object = new JsonObject();
    object.addProperty("id", id);
    object.addProperty("count", count);
    return object;
  }
}
