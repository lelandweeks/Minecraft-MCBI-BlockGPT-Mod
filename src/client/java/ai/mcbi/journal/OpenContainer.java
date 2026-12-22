package ai.mcbi.journal;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

// The container screen the player has open. isShared is whether other players can reach its world.
// Client thread only.
record OpenContainer(
    AbstractContainerMenu menu,
    CompletableFuture<Optional<ContainerOrigin>> origin,
    boolean isShared,
    PutDetector puts) {
  // True once an item the player put in has stayed.
  boolean look(Player player) {
    final Map<String, Integer> inContainer = new HashMap<>();
    for (Slot slot : menu.slots) {
      if (!(slot.container instanceof Inventory)) {
        add(slot.getItem(), inContainer);
      }
    }
    final Map<String, Integer> onPlayer = new HashMap<>();
    player.getInventory().forEach(stack -> add(stack, onPlayer));
    add(menu.getCarried(), onPlayer);
    return puts.look(inContainer, onPlayer);
  }

  private static void add(ItemStack stack, Map<String, Integer> counts) {
    if (!stack.isEmpty()) {
      // With the item's components, so a worn pickaxe swapped for a fresh one is a move.
      final String kind =
          BuiltInRegistries.ITEM.getKey(stack.getItem())
              + "#"
              + ItemStack.hashItemAndComponents(stack);
      counts.merge(kind, stack.getCount(), Integer::sum);
    }
  }
}
