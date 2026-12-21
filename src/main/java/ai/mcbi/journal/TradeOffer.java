package ai.mcbi.journal;

import java.util.List;

// costs holds one item stack or two, at the price the player is asked. enchantments are those on
// the given item, an enchanted book's included.
public record TradeOffer(
    List<TradeItem> costs,
    TradeItem gives,
    List<TradeEnchantment> enchantments,
    int uses,
    int maxUses,
    boolean isSoldOut) {
  public TradeOffer {
    costs = List.copyOf(costs);
    enchantments = List.copyOf(enchantments);
  }
}
