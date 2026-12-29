package ai.mcbi.answers;

import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;

// Whether the open world has what an id names. Biomes and enchantments come with the world, so a
// data pack's count too. Client thread only, inside a world.
final class GameIds {
  private GameIds() {}

  static boolean hasBiome(String id) {
    return hasInWorld(Registries.BIOME, id);
  }

  // Empty when the game has what the player asks for.
  static Optional<Component> describeUnknown(WantedTrade wanted) {
    return switch (wanted) {
      case WantedTrade.SellsEnchantment sells -> describeUnknownEnchantment(sells.enchantment());
      case WantedTrade.SellsItem sells -> describeUnknownItem(sells.item());
      case WantedTrade.BuysItem buys -> describeUnknownItem(buys.item());
    };
  }

  private static Optional<Component> describeUnknownEnchantment(String id) {
    return hasInWorld(Registries.ENCHANTMENT, id)
        ? Optional.empty()
        : Optional.of(Component.translatable("mcbi.answers.no_enchantment", id));
  }

  private static Optional<Component> describeUnknownItem(String id) {
    return BuiltInRegistries.ITEM.containsKey(Identifier.parse(id))
        ? Optional.empty()
        : Optional.of(Component.translatable("mcbi.answers.no_item", id));
  }

  private static <T> boolean hasInWorld(ResourceKey<Registry<T>> registry, String id) {
    return Minecraft.getInstance()
        .level
        .registryAccess()
        .lookupOrThrow(registry)
        .containsKey(Identifier.parse(id));
  }
}
