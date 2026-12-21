package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ai.mcbi.port.TestRegistries;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.List;
import net.minecraft.SharedConstants;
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

class ItemFormatTest {
  // The data version of Minecraft 1.20.4, before item components replaced NBT tags.
  private static final int DATA_VERSION_1_20_4 = 3700;

  private static final ItemFormat FORMAT = new ItemFormat();
  private static HolderLookup.Provider registries;

  @BeforeAll
  static void startGame() {
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
    registries = TestRegistries.load();
  }

  @Test
  void itemWithComponentsReadsBackTheSame() {
    final var book = new ItemStack(Items.ENCHANTED_BOOK);
    final var shulker = new ItemStack(Items.SHULKER_BOX);
    shulker.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(book)));
    shulker.set(DataComponents.CUSTOM_NAME, Component.literal("Spare tools"));
    final var sword = new ItemStack(Items.DIAMOND_SWORD);
    sword.enchant(
        registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 5);

    for (ItemStack stack : List.of(shulker, sword, new ItemStack(Items.COBBLESTONE, 64))) {
      final ItemStack read = roundTrip(stack, FORMAT.current());

      assertTrue(ItemStack.matches(stack, read), () -> "read back " + read);
    }
  }

  @Test
  void theItemsInAShulkerBoxAndInABundleInItAreWrittenInsideThem() {
    final String bundle =
        "{\"id\":\"minecraft:bundle\",\"count\":1,\"components\":{\"minecraft:bundle_contents\":["
            + "{\"id\":\"minecraft:diamond\",\"count\":5}]}}";
    final String shulkerBox =
        "{\"id\":\"minecraft:shulker_box\",\"count\":1,\"components\":{\"minecraft:container\":["
            + "{\"slot\":0,\"item\":"
            + bundle
            + "}]}}";
    final ItemStack held = FORMAT.decode(new StoredItem(shulkerBox), registries).orElseThrow();

    final StoredItem written = FORMAT.encode(held, registries).orElseThrow();

    final JsonObject inBox =
        JsonParser.parseString(written.json())
            .getAsJsonObject()
            .getAsJsonObject("components")
            .getAsJsonArray("minecraft:container")
            .get(0)
            .getAsJsonObject()
            .getAsJsonObject("item");
    assertEquals("minecraft:bundle", inBox.get("id").getAsString());
    assertEquals(
        JsonParser.parseString("[{\"id\":\"minecraft:diamond\",\"count\":5}]"),
        inBox.getAsJsonObject("components").get("minecraft:bundle_contents"));
  }

  @Test
  void itemFromAnOlderGameIsUpgraded() {
    final JsonObject old =
        JsonParser.parseString(
                "{\"id\": \"minecraft:diamond_sword\", \"Count\": 1, \"tag\": {\"Damage\": 5}}")
            .getAsJsonObject();

    final JsonObject upgraded = FORMAT.upgrade(old, DATA_VERSION_1_20_4);
    final ItemStack read =
        FORMAT.decode(new StoredItem(upgraded.toString()), registries).orElseThrow();

    assertEquals(Items.DIAMOND_SWORD, read.getItem());
    assertEquals(5, read.getDamageValue());
  }

  @Test
  void itemFromThisGameIsLeftAsItIs() {
    final StoredItem stored =
        FORMAT.encode(new ItemStack(Items.STONE, 3), registries).orElseThrow();
    final JsonObject json = JsonParser.parseString(stored.json()).getAsJsonObject();

    assertEquals(json, FORMAT.upgrade(json, FORMAT.current()));
  }

  private static ItemStack roundTrip(ItemStack stack, int dataVersion) {
    final StoredItem stored = FORMAT.encode(stack, registries).orElseThrow();
    final JsonObject json = JsonParser.parseString(stored.json()).getAsJsonObject();
    final JsonObject upgraded = FORMAT.upgrade(json, dataVersion);
    return FORMAT.decode(new StoredItem(upgraded.toString()), registries).orElseThrow();
  }
}
