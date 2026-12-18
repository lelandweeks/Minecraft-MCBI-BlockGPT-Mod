package ai.mcbi.share;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Optional;

// The context a shared question carries. README.md lists every field; change both together.
public record WorldDetails(
    String gameVersion,
    String dimension,
    Optional<String> biome,
    Optional<String> heldItem,
    List<ItemCount> inventory) {
  public WorldDetails {
    inventory = List.copyOf(inventory);
  }

  public JsonObject toJson() {
    final var items = new JsonArray();
    inventory.forEach(item -> items.add(item.toJson()));
    final var object = new JsonObject();
    object.addProperty("game_version", gameVersion);
    object.addProperty("dimension", dimension);
    biome.ifPresent(id -> object.addProperty("biome", id));
    heldItem.ifPresent(id -> object.addProperty("held_item", id));
    object.add("inventory", items);
    return object;
  }
}
