package ai.mcbi.journal;

import java.util.List;
import java.util.Optional;

// contents holds what a shulker box or other item with a container inside carries.
public record StoredItem(
    String id,
    int count,
    List<EnchantmentLevel> enchantments,
    List<EnchantmentLevel> storedEnchantments,
    int repairCost,
    Optional<String> customName,
    List<StoredItem> contents) {
  public StoredItem {
    enchantments = List.copyOf(enchantments);
    storedEnchantments = List.copyOf(storedEnchantments);
    contents = List.copyOf(contents);
  }
}
