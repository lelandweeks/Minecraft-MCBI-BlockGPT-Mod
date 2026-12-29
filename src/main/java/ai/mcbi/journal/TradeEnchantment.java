package ai.mcbi.journal;

import com.google.gson.JsonObject;

public record TradeEnchantment(String id, int level) {
  JsonObject toJson() {
    final var object = new JsonObject();
    object.addProperty("id", id);
    object.addProperty("level", level);
    return object;
  }
}
