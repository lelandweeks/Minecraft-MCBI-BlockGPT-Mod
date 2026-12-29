package ai.mcbi.share;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ai.mcbi.journal.EnderChestContents;
import ai.mcbi.journal.StoredItem;
import ai.mcbi.port.TestRegistries;
import com.google.gson.JsonObject;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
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
    registries = TestRegistries.load();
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
            + "\"position\":{\"x\":120,\"y\":64,\"z\":-30},\"biome\":\"minecraft:plains\",\"held_item\":\"minecraft:iron_pickaxe\","
            + "\"inventory\":[{\"id\":\"minecraft:cobblestone\",\"count\":128},"
            + "{\"id\":\"minecraft:iron_pickaxe\",\"count\":1},"
            + "{\"id\":\"minecraft:shulker_box\",\"count\":1}],\"ender_chest\":null}",
        details(pickaxe, inventory).toJson().toString());
  }

  @Test
  void anEmptyHandSendsNoHeldItem() {
    assertEquals(Optional.empty(), ItemCounts.itemId(ItemStack.EMPTY));
    assertEquals(
        "{\"game_version\":\"26.4\",\"dimension\":\"minecraft:overworld\","
            + "\"position\":{\"x\":120,\"y\":64,\"z\":-30},\"biome\":\"minecraft:plains\",\"inventory\":[],\"ender_chest\":null}",
        details(ItemStack.EMPTY, List.of()).toJson().toString());
  }

  @Test
  void theEnderChestIsSentWithTheTimeItWasLastOpened() {
    final var enderChest =
        EnderChestContents.recorded(
            Instant.parse("2026-12-13T10:15:30Z"),
            List.of(new StoredItem("{\"id\":\"minecraft:diamond\",\"count\":23}")));

    final JsonObject json =
        details(ItemStack.EMPTY, List.of()).withEnderChest(Optional.of(enderChest)).toJson();

    assertEquals(
        "{\"time\":\"2026-12-13T10:15:30Z\","
            + "\"items\":[{\"id\":\"minecraft:diamond\",\"count\":23}]}",
        json.get("ender_chest").toString());
  }

  private static WorldDetails details(ItemStack held, List<ItemStack> inventory) {
    return new WorldDetails(
        "26.4",
        "minecraft:overworld",
        new BlockPos(120, 64, -30),
        Optional.of("minecraft:plains"),
        ItemCounts.itemId(held),
        ItemCounts.addUp(inventory),
        Optional.empty());
  }
}
