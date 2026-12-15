package ai.mcbi.share;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

public final class ItemCounts {
  private ItemCounts() {}

  public static Optional<String> itemId(ItemStack stack) {
    return stack.isEmpty()
        ? Optional.empty()
        : Optional.of(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
  }

  // Added up by item id, in id order. Nothing else on a stack is read: a custom name can hold
  // personal text.
  public static List<ItemCount> addUp(List<ItemStack> stacks) {
    final Map<String, Long> countsById = new TreeMap<>();
    for (ItemStack stack : stacks) {
      itemId(stack).ifPresent(id -> countsById.merge(id, (long) stack.getCount(), Long::sum));
    }
    final List<ItemCount> counts = new ArrayList<>();
    countsById.forEach((id, count) -> counts.add(new ItemCount(id, count)));
    return counts;
  }
}
