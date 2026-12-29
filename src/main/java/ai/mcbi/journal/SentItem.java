package ai.mcbi.journal;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Optional;

// Everything mcbi.ai is sent about an item. contents is what a shulker box or bundle holds, and
// those items have no contents of their own. docs/what-is-sent.md lists every field; change
// both together.
public record SentItem(
    String id,
    int count,
    List<TradeEnchantment> enchantments,
    Optional<String> potion,
    List<SentItem> contents) {
  public SentItem {
    enchantments = List.copyOf(enchantments);
    contents = List.copyOf(contents);
  }

  SentItem withCount(int changed) {
    return new SentItem(id, changed, enchantments, potion, contents);
  }

  SentItem withContents(List<SentItem> changed) {
    return new SentItem(id, count, enchantments, potion, changed);
  }

  public JsonObject toJson() {
    final var object = new JsonObject();
    object.addProperty("id", id);
    object.addProperty("count", count);
    if (!enchantments.isEmpty()) {
      final var array = new JsonArray();
      enchantments.forEach(enchantment -> array.add(enchantment.toJson()));
      object.add("enchantments", array);
    }
    potion.ifPresent(potionId -> object.addProperty("potion", potionId));
    if (!contents.isEmpty()) {
      final var array = new JsonArray();
      contents.forEach(item -> array.add(item.toJson()));
      object.add("contents", array);
    }
    return object;
  }
}
