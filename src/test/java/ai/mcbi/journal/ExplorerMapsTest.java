package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumingThat;

import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ExplorerMapsTest {
  private static final String CAMP_ITEM = "minecraft:abandoned_camp_map";
  private static final String CAMP_MARKER = "minecraft:abandoned_camp";

  @BeforeAll
  static void startGame() {
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
  }

  @ParameterizedTest
  @CsvSource({
    "ocean_monument_map, monument, on_ocean_monument_maps",
    "woodland_mansion_map, mansion, on_woodland_mansion_maps",
    "buried_trial_chambers_map, trial_chambers, on_buried_trial_chambers_maps",
    "jungle_pyramid_map, jungle_temple, on_jungle_pyramid_maps",
    "swamp_hut_map, swamp_hut, on_swamp_hut_maps",
    "desert_village_map, village_desert, on_desert_village_maps",
    "plains_village_map, village_plains, on_plains_village_maps",
    "savanna_village_map, village_savanna, on_savanna_village_maps",
    "snowy_village_map, village_snowy, on_snowy_village_maps",
    "taiga_village_map, village_taiga, on_taiga_village_maps",
    "buried_treasure_map, red_x, on_treasure_maps",
    "buried_ancient_city_map, ancient_city, on_ancient_city_maps",
    "buried_mineshaft_map, mineshaft, on_mineshaft_maps",
    "desert_pyramid_map, desert_pyramid, on_desert_pyramid_maps",
    "warm_ocean_ruins_map, ocean_ruin_warm, on_ocean_ruin_warm_maps"
  })
  void findsTheStructureTagOfEachExplorerMap(String item, String marker, String tag) {
    final String nameKey = "item.minecraft." + item;

    assumingThat(hasExplorerMapItems(), () -> assertIsInTheGame(item, marker, tag));
    assertEquals(
        Optional.of("minecraft:" + tag),
        ExplorerMaps.structureTag(
            "minecraft:" + item, "minecraft:" + marker, Optional.of(nameKey)));
  }

  @ParameterizedTest
  @CsvSource({
    "bamboo_camp_map, bamboo_jungle",
    "birch_forest_camp_map, birch_forest",
    "cherry_grove_camp_map, cherry_grove",
    "dappled_forest_camp_map, dappled_forest",
    "flower_forest_camp_map, flower_forest",
    "pale_garden_camp_map, pale_garden",
    "swamp_camp_map, swamp",
    "windswept_forest_camp_map, windswept_forest"
  })
  void tellsCampMapsApartByTheNameTheGameGivesThem(String name, String biome) {
    final String tag = "on_abandoned_camp_" + biome;

    assumingThat(
        hasExplorerMapItems(),
        () -> assertIsInTheGame("abandoned_camp_map", "abandoned_camp", tag));
    assertEquals(
        Optional.of("minecraft:" + tag),
        ExplorerMaps.structureTag(CAMP_ITEM, CAMP_MARKER, Optional.of("filled_map." + name)));
  }

  @ParameterizedTest
  @CsvSource({
    "monument, on_ocean_explorer_maps",
    "mansion, on_woodland_explorer_maps",
    "trial_chambers, on_trial_chambers_maps",
    "jungle_temple, on_jungle_explorer_maps",
    "swamp_hut, on_swamp_explorer_maps",
    "village_desert, on_desert_village_maps",
    "village_plains, on_plains_village_maps",
    "village_savanna, on_savanna_village_maps",
    "village_snowy, on_snowy_village_maps",
    "village_taiga, on_taiga_village_maps",
    "red_x, on_treasure_maps"
  })
  void findsTheStructureTagOfEachFilledMapByItsMarker(String marker, String tag) {
    assumingThat(!hasExplorerMapItems(), () -> assertIsInTheGame("filled_map", marker, tag));
    assertEquals(Optional.of("minecraft:" + tag), structureTag("filled_map", marker));
  }

  @Test
  void aCampMapWithoutOneOfThoseNamesIsLeftOut() {
    assertEquals(
        Optional.empty(), ExplorerMaps.structureTag(CAMP_ITEM, CAMP_MARKER, Optional.empty()));
    assertEquals(
        Optional.empty(),
        ExplorerMaps.structureTag(
            CAMP_ITEM, CAMP_MARKER, Optional.of("item.minecraft.abandoned_camp_map")));
  }

  @Test
  void aMarkerOnAnotherItemIsLeftOut() {
    assertEquals(Optional.empty(), structureTag("desert_village_map", "village_plains"));
    assertEquals(Optional.empty(), structureTag("plains_village_map", "mansion"));
  }

  @Test
  void aMarkerThatNamesNoStructureIsLeftOut() {
    assertEquals(Optional.empty(), structureTag("filled_map", "target_x"));
    assertEquals(Optional.empty(), structureTag("filled_map", "banner_white"));
  }

  private static Optional<String> structureTag(String item, String marker) {
    return ExplorerMaps.structureTag(
        "minecraft:" + item, "minecraft:" + marker, Optional.of("item.minecraft." + item));
  }

  // Since 26.3 each explorer map is its own item.
  private static boolean hasExplorerMapItems() {
    return BuiltInRegistries.ITEM.containsKey(
        Identifier.withDefaultNamespace("ocean_monument_map"));
  }

  private static void assertIsInTheGame(String item, String marker, String tag) {
    assertTrue(BuiltInRegistries.ITEM.containsKey(Identifier.withDefaultNamespace(item)));
    assertTrue(
        BuiltInRegistries.MAP_DECORATION_TYPE.containsKey(Identifier.withDefaultNamespace(marker)));
    assertNotNull(
        ExplorerMaps.class.getResource("/data/minecraft/tags/worldgen/structure/" + tag + ".json"));
  }
}
