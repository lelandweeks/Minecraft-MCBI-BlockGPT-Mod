package ai.mcbi.journal;

import static ai.mcbi.net.JsonFields.arrayField;
import static ai.mcbi.net.JsonFields.objectField;
import static ai.mcbi.net.JsonFields.stringField;
import static ai.mcbi.net.JsonFields.wholeNumberField;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

// Turns items in the game's own format into the form mcbi.ai is sent. A custom name can hold
// personal text, so only the fields named here are read.
public final class SentItems {
  // The game's namespace:path form, with the characters it allows in each part.
  private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

  private SentItems() {}

  // Leaves out an item whose id is not in the game's form.
  public static List<SentItem> from(List<StoredItem> items) {
    final List<SentItem> sent = new ArrayList<>();
    for (StoredItem stored : items) {
      final JsonObject item = JsonParser.parseString(stored.json()).getAsJsonObject();
      final List<SentItem> held = new ArrayList<>();
      addHeld(item, held);
      withoutContents(item).ifPresent(outer -> sent.add(outer.withContents(addUp(held))));
    }
    return sent;
  }

  // Adds the items in a shulker box or bundle, and the items in those, to held.
  private static void addHeld(JsonObject item, List<SentItem> held) {
    final JsonObject components = components(item);
    if (id(item, "id").filter(ContainerScreens::isShulkerBox).isPresent()) {
      for (JsonObject slot : objects(components, "minecraft:container")) {
        objectField(slot, "item").ifPresent(inner -> addWithHeld(inner, held));
      }
    }
    for (JsonObject inner : objects(components, "minecraft:bundle_contents")) {
      addWithHeld(inner, held);
    }
  }

  private static void addWithHeld(JsonObject item, List<SentItem> held) {
    withoutContents(item).ifPresent(held::add);
    addHeld(item, held);
  }

  // One entry for each kind of item, in the order they were found.
  private static List<SentItem> addUp(List<SentItem> items) {
    final Map<SentItem, Integer> countsByKind = new LinkedHashMap<>();
    for (SentItem item : items) {
      countsByKind.merge(item.withCount(1), item.count(), Integer::sum);
    }
    final List<SentItem> sums = new ArrayList<>();
    countsByKind.forEach((kind, count) -> sums.add(kind.withCount(count)));
    return sums;
  }

  private static Optional<SentItem> withoutContents(JsonObject item) {
    final JsonObject components = components(item);
    // The game leaves a count of 1 out of an item inside another.
    final int count = wholeNumberField(item, "count", 1, Integer.MAX_VALUE).orElse(1);
    return id(item, "id")
        .map(id ->
            new SentItem(
                id,
                count,
                enchantments(components),
                objectField(components, "minecraft:potion_contents")
                    .flatMap(potion -> id(potion, "potion")),
                List.of()));
  }

  // An item's own and those stored in an enchanted book, in id order, so the same item is always
  // written the same way.
  private static List<TradeEnchantment> enchantments(JsonObject components) {
    final List<TradeEnchantment> enchantments = new ArrayList<>();
    for (String name : List.of("minecraft:enchantments", "minecraft:stored_enchantments")) {
      final JsonObject levels = objectField(components, name).orElseGet(JsonObject::new);
      for (String id : levels.keySet()) {
        wholeNumberField(levels, id, 1, Integer.MAX_VALUE)
            .filter(level -> ID.matcher(id).matches())
            .ifPresent(level -> enchantments.add(new TradeEnchantment(id, level)));
      }
    }
    enchantments.sort(Comparator.comparing(TradeEnchantment::id));
    return enchantments;
  }

  private static Optional<String> id(JsonObject object, String name) {
    return stringField(object, name).filter(id -> ID.matcher(id).matches());
  }

  private static JsonObject components(JsonObject item) {
    return objectField(item, "components").orElseGet(JsonObject::new);
  }

  private static List<JsonObject> objects(JsonObject components, String name) {
    return arrayField(components, name).orElseGet(JsonArray::new).asList().stream()
        .filter(JsonElement::isJsonObject)
        .map(JsonElement::getAsJsonObject)
        .toList();
  }
}
