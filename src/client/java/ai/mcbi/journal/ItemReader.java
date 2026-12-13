package ai.mcbi.journal;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

final class ItemReader {
  private ItemReader() {}

  static StoredItem read(ItemStack stack) {
    return new StoredItem(
        BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),
        stack.getCount(),
        levels(stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY)),
        levels(stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY)),
        stack.getOrDefault(DataComponents.REPAIR_COST, 0),
        Optional.ofNullable(stack.get(DataComponents.CUSTOM_NAME)).map(Component::getString),
        stack
            .getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
            .nonEmptyItemCopyStream()
            .map(ItemReader::read)
            .toList());
  }

  // Sorted by id, since the game keeps enchantments in no fixed order.
  private static List<EnchantmentLevel> levels(ItemEnchantments enchantments) {
    final List<EnchantmentLevel> levels = new ArrayList<>();
    for (Object2IntMap.Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
      final int level = entry.getIntValue();
      entry
          .getKey()
          .getRegisteredNameIfPresent()
          .ifPresent(id -> levels.add(new EnchantmentLevel(id, level)));
    }
    levels.sort(Comparator.comparing(EnchantmentLevel::id));
    return levels;
  }
}
