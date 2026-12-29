package ai.mcbi.answers;

import ai.mcbi.journal.TradeOffer;

// What the player asks a villager for. Ids are in the game's namespace:path form.
public sealed interface WantedTrade {
  String EMERALD = "minecraft:emerald";

  boolean isMetBy(TradeOffer offer);

  record SellsEnchantment(String enchantment) implements WantedTrade {
    @Override
    public boolean isMetBy(TradeOffer offer) {
      return offer.enchantments().stream().anyMatch(held -> held.id().equals(enchantment));
    }
  }

  record SellsItem(String item) implements WantedTrade {
    @Override
    public boolean isMetBy(TradeOffer offer) {
      return offer.gives().id().equals(item);
    }
  }

  // A villager that takes the item as part of a price, such as a book for an enchanted one, does
  // not buy it.
  record BuysItem(String item) implements WantedTrade {
    @Override
    public boolean isMetBy(TradeOffer offer) {
      return offer.gives().id().equals(EMERALD)
          && offer.costs().stream().anyMatch(cost -> cost.id().equals(item));
    }
  }
}
