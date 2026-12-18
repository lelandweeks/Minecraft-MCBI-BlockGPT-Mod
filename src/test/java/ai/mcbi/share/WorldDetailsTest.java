package ai.mcbi.share;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.Enchantments;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class WorldDetailsTest {
  private static HolderLookup.Provider registries;

  @BeforeAll
  static void startGame() {
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
    registries = VanillaRegistries.createWorldLookup();
    // Item components are bound once registries load, as the game does when a world starts.
    BuiltInRegistries.DATA_COMPONENT_INITIALIZERS
        .build(registries)
        .forEach(DataComponentInitializers.PendingComponents::apply);
  }

  @Test
  void addsUpTheInventoryByIdWithNoNamesEnchantmentsOrContents() {
    final var pickaxe = new ItemStack(Items.IRON_PICKAXE);
    pickaxe.set(DataComponents.CUSTOM_NAME, Component.literal("Steve Smith's pickaxe"));
    pickaxe.enchant(
        registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY), 3);
    final var shulkerBox = new ItemStack(Items.SHULKER_BOX);
    shulkerBox.set(
        DataComponents.CONTAINER,
        ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND, 5))));
    final List<ItemStack> inventory =
        List.of(
            pickaxe,
            new ItemStack(Items.COBBLESTONE, 64),
            ItemStack.EMPTY,
            shulkerBox,
            new ItemStack(Items.COBBLESTONE, 64));

    assertEquals(
        "{\"game_version\":\"26.4\",\"dimension\":\"minecraft:overworld\","
            + "\"biome\":\"minecraft:plains\",\"held_item\":\"minecraft:iron_pickaxe\","
            + "\"inventory\":[{\"id\":\"minecraft:cobblestone\",\"count\":128},"
            + "{\"id\":\"minecraft:iron_pickaxe\",\"count\":1},"
            + "{\"id\":\"minecraft:shulker_box\",\"count\":1}]}",
        details(pickaxe, inventory).toJson().toString());
  }

  @Test
  void anEmptyHandSendsNoHeldItem() {
    assertEquals(Optional.empty(), ItemCounts.itemId(ItemStack.EMPTY));
    assertEquals(
        "{\"game_version\":\"26.4\",\"dimension\":\"minecraft:overworld\","
            + "\"biome\":\"minecraft:plains\",\"inventory\":[]}",
        details(ItemStack.EMPTY, List.of()).toJson().toString());
  }

  private static WorldDetails details(ItemStack held, List<ItemStack> inventory) {
    return new WorldDetails(
        SharedConstants.getCurrentVersion().name(),
        "minecraft:overworld",
        Optional.of("minecraft:plains"),
        ItemCounts.itemId(held),
        ItemCounts.addUp(inventory));
  }
}
