package ai.mcbi.share;

import ai.mcbi.journal.EnderChestContents;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;

// The context every question carries. docs/what-is-sent.md lists every field; change both together.
// enderChest is empty when the world has no record of it.
public record WorldDetails(
    String gameVersion,
    String dimension,
    BlockPos position,
    Optional<String> biome,
    Optional<String> heldItem,
    List<ItemCount> inventory,
    Optional<EnderChestContents> enderChest) {
  public WorldDetails {
    inventory = List.copyOf(inventory);
  }

  public WorldDetails withEnderChest(Optional<EnderChestContents> changed) {
    return new WorldDetails(gameVersion, dimension, position, biome, heldItem, inventory, changed);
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
    // mcbi.ai reads a missing field as a mod too old to send it.
    object.add(
        "ender_chest",
        enderChest.<JsonElement>map(WorldDetails::enderChestJson).orElse(JsonNull.INSTANCE));
    return object;
  }

  private static JsonObject enderChestJson(EnderChestContents contents) {
    final var items = new JsonArray();
    contents.sentItems().orElseThrow().forEach(item -> items.add(item.toJson()));
    final var object = new JsonObject();
    object.addProperty("time", contents.time().toString());
    object.add("items", items);
    return object;
  }
}
