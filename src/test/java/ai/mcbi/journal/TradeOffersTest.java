package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ai.mcbi.port.TestRegistries;
import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class TradeOffersTest {
  private static HolderLookup.Provider registries;

  @BeforeAll
  static void startGame() {
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
    registries = TestRegistries.load();
  }

  @Test
  void everyFieldIsReadWithASoldOutOfferAndAnEnchantedBook() {
    final var mending =
        registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.MENDING);
    final ItemStack book = EnchantmentHelper.createBook(new EnchantmentInstance(mending, 1));
    final var soldOut =
        new MerchantOffer(
            new ItemCost(Items.EMERALD, 12),
            Optional.of(new ItemCost(Items.BOOK)),
            book,
            12,
            12,
            5,
            0.2F);
    final var open =
        new MerchantOffer(
            new ItemCost(Items.PAPER, 24), new ItemStack(Items.EMERALD), 16, 2, 0.05F);

    assertEquals(
        List.of(
            new TradeOffer(
                List.of(new TradeItem("minecraft:emerald", 12), new TradeItem("minecraft:book", 1)),
                new TradeItem("minecraft:enchanted_book", 1),
                List.of(new TradeEnchantment("minecraft:mending", 1)),
                12,
                12,
                true),
            new TradeOffer(
                List.of(new TradeItem("minecraft:paper", 24)),
                new TradeItem("minecraft:emerald", 1),
                List.of(),
                0,
                16,
                false)),
        TradeOffers.read(List.of(soldOut, open)));
  }

  @Test
  void negativeUsesAreReadAsNone() {
    final var unlimited =
        new MerchantOffer(
            new ItemCost(Items.PAPER),
            Optional.empty(),
            new ItemStack(Items.EMERALD),
            -1000,
            -1,
            2,
            0.05F);

    final TradeOffer read = TradeOffers.read(List.of(unlimited)).getFirst();

    assertEquals(0, read.uses());
    assertEquals(0, read.maxUses());
  }

  @Test
  void aWanderingTraderIsNotRecorded() {
    assertTrue(TradeOffers.isRecorded(entity("villager")));
    assertFalse(TradeOffers.isRecorded(entity("wandering_trader")));
  }

  private static EntityType<?> entity(String name) {
    return BuiltInRegistries.ENTITY_TYPE
        .getOptional(Identifier.withDefaultNamespace(name))
        .orElseThrow();
  }
}
