package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ai.mcbi.port.TestRegistries;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

// Each item goes through the game's own item codec first, so a change to its format fails here.
class SentItemsTest {
  private static final ItemFormat FORMAT = new ItemFormat();
  private static HolderLookup.Provider registries;

  @BeforeAll
  static void startGame() {
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
    registries = TestRegistries.load();
  }

  @Test
  void theIdCountEnchantmentsAndPotionAreKept() {
    assertSent("{'id':'minecraft:diamond','count':23}", "{'id':'minecraft:diamond','count':23}");
    assertSent(
        "{'id':'minecraft:diamond_sword','count':1,'enchantments':["
            + "{'id':'minecraft:looting','level':3},{'id':'minecraft:sharpness','level':5}]}",
        "{'id':'minecraft:diamond_sword','components':{'minecraft:enchantments':"
            + "{'minecraft:sharpness':5,'minecraft:looting':3}}}");
    assertSent(
        "{'id':'minecraft:enchanted_book','count':1,"
            + "'enchantments':[{'id':'minecraft:mending','level':1}]}",
        "{'id':'minecraft:enchanted_book','components':{'minecraft:stored_enchantments':"
            + "{'minecraft:mending':1}}}");
    assertSent(
        "{'id':'minecraft:potion','count':1,'potion':'minecraft:strong_healing'}",
        "{'id':'minecraft:potion','components':{'minecraft:potion_contents':"
            + "{'potion':'minecraft:strong_healing'}}}");
  }

  @Test
  void customNamesDamageAndLoreAreLeftOut() {
    assertSent(
        "{'id':'minecraft:diamond_pickaxe','count':1}",
        "{'id':'minecraft:diamond_pickaxe','components':{'minecraft:custom_name':'Steve Smith',"
            + "'minecraft:lore':['My house'],'minecraft:damage':12}}");
  }

  @Test
  void whatABoxAndTheBundlesInItHoldIsOneListAddedUpByKind() {
    assertSent(
        "{'id':'minecraft:shulker_box','count':1,'contents':["
            + "{'id':'minecraft:gold_ingot','count':74},"
            + "{'id':'minecraft:bundle','count':1},"
            + "{'id':'minecraft:enchanted_book','count':1,"
            + "'enchantments':[{'id':'minecraft:mending','level':1}]}]}",
        "{'id':'minecraft:shulker_box','components':{'minecraft:container':["
            + "{'slot':0,'item':{'id':'minecraft:gold_ingot','count':64}},"
            + "{'slot':5,'item':{'id':'minecraft:bundle','components':{'minecraft:bundle_contents':["
            + "{'id':'minecraft:gold_ingot','count':10}]}}},"
            + "{'slot':9,'item':{'id':'minecraft:enchanted_book','components':"
            + "{'minecraft:stored_enchantments':{'minecraft:mending':1}}}}]}}");
  }

  @Test
  void whatAnyOtherItemHoldsIsLeftOut() {
    assertSent(
        "{'id':'minecraft:barrel','count':1}",
        "{'id':'minecraft:barrel','components':{'minecraft:container':["
            + "{'slot':0,'item':{'id':'minecraft:diamond','count':5}}]}}");
  }

  @Test
  void anItemWhoseIdIsNotInTheGamesFormIsLeftOutAlone() {
    final List<SentItem> sent =
        SentItems.from(
            List.of(
                new StoredItem("{\"id\":\"Steve's sword\",\"count\":1}"),
                new StoredItem("{\"id\":\"minecraft:stone\",\"count\":2}")));

    assertEquals(
        List.of("{\"id\":\"minecraft:stone\",\"count\":2}"),
        sent.stream().map(item -> item.toJson().toString()).toList());
  }

  // Both in JSON with single quotes.
  private static void assertSent(String expected, String item) {
    final StoredItem stored =
        FORMAT
            .decode(new StoredItem(item.replace('\'', '"')), registries)
            .flatMap(stack -> FORMAT.encode(stack, registries))
            .orElseThrow();

    final List<String> sent =
        SentItems.from(List.of(stored)).stream().map(json -> json.toJson().toString()).toList();

    assertEquals(List.of(expected.replace('\'', '"')), sent);
  }
}
