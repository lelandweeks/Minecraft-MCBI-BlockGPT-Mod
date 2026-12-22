package ai.mcbi.journal;

import ai.mcbi.Mcbi;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.item.ItemStack;

// Items as the game's item codec writes them, upgraded through the game's data fixer.
public final class ItemFormat implements ItemVersions {
  @Override
  public int current() {
    return SharedConstants.getCurrentVersion().dataVersion().version();
  }

  @Override
  public JsonObject upgrade(JsonObject item, int dataVersion) {
    final Dynamic<JsonElement> fixed =
        DataFixers.getDataFixer()
            .update(
                References.ITEM_STACK,
                new Dynamic<>(JsonOps.INSTANCE, item),
                dataVersion,
                current());
    return fixed.getValue().getAsJsonObject();
  }

  // Empty for a stack the codec cannot write, such as an empty one.
  public Optional<StoredItem> encode(ItemStack stack, HolderLookup.Provider registries) {
    return ItemStack.CODEC
        .encodeStart(registries.createSerializationContext(JsonOps.INSTANCE), stack)
        .resultOrPartial(error -> Mcbi.LOGGER.warn("Could not record an item: {}", error))
        .map(json -> new StoredItem(json.toString()));
  }

  public Optional<ItemStack> decode(StoredItem item, HolderLookup.Provider registries) {
    return ItemStack.CODEC
        .parse(
            registries.createSerializationContext(JsonOps.INSTANCE),
            JsonParser.parseString(item.json()))
        .resultOrPartial(error -> Mcbi.LOGGER.warn("Could not read an item: {}", error));
  }
}
