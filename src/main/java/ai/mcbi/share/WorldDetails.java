package ai.mcbi.share;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;

// The context every question carries. README.md lists every field; change both together.
public record WorldDetails(
    String gameVersion,
    String dimension,
    BlockPos position,
    Optional<String> biome,
    Optional<String> heldItem,
    List<ItemCount> inventory) {
  public WorldDetails {
    inventory = List.copyOf(inventory);
  }

  public JsonObject toJson() {
    final var place = new JsonObject();
    place.addProperty("x", position.getX());
    place.addProperty("y", position.getY());
    place.addProperty("z", position.getZ());
    final var items = new JsonArray();
    inventory.forEach(item -> items.add(item.toJson()));
    final var object = new JsonObject();
    object.addProperty("game_version", gameVersion);
    object.addProperty("dimension", dimension);
    object.add("position", place);
    biome.ifPresent(id -> object.addProperty("biome", id));
    heldItem.ifPresent(id -> object.addProperty("held_item", id));
    object.add("inventory", items);
    return object;
  }
}
