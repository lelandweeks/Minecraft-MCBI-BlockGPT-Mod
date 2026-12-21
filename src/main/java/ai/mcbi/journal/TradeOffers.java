package ai.mcbi.journal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.trading.MerchantOffer;

// Reads the trades the game sends when a villager's screen opens.
public final class TradeOffers {
  private static final String VILLAGER = "minecraft:villager";

  private TradeOffers() {}

  // False for a wandering trader, whose trades leave with it.
  public static boolean isRecorded(EntityType<?> trader) {
    return VILLAGER.equals(BuiltInRegistries.ENTITY_TYPE.getKey(trader).toString());
  }

  public static List<TradeOffer> read(List<MerchantOffer> offers) {
    return offers.stream().map(TradeOffers::read).toList();
  }

  private static TradeOffer read(MerchantOffer offer) {
    final List<TradeItem> costs = new ArrayList<>();
    costs.add(item(offer.getCostA()));
    if (!offer.getCostB().isEmpty()) {
      costs.add(item(offer.getCostB()));
    }
    // A server or a map can give an offer negative uses, which the journal does not hold.
    return new TradeOffer(
        costs,
        item(offer.getResult()),
        enchantments(offer.getResult()),
        Math.max(0, offer.getUses()),
        Math.max(0, offer.getMaxUses()),
        offer.isOutOfStock());
  }

  private static TradeItem item(ItemStack stack) {
    return new TradeItem(
        BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack.getCount());
  }

  // In id order, so the same offer is always written the same way.
  private static List<TradeEnchantment> enchantments(ItemStack stack) {
    return EnchantmentHelper.getEnchantmentsForCrafting(stack).entrySet().stream()
        .map(entry -> new TradeEnchantment(entry.getKey().getRegisteredName(), entry.getIntValue()))
        .sorted(Comparator.comparing(TradeEnchantment::id))
        .toList();
  }
}
