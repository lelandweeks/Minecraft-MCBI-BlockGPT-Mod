package ai.mcbi.journal;

import java.util.Map;
import java.util.Optional;

// The structure tag each of the game's explorer maps was made to find, told from the item and its
// marker. A data pack can make the same pair for another structure, and the game turns older maps
// into these items by their marker alone, so CarriedMaps also checks the structure is there.
public final class ExplorerMaps {
  private static final String CAMP_ITEM = "minecraft:abandoned_camp_map";
  private static final String CAMP_MARKER = "minecraft:abandoned_camp";

  private static final Map<String, Target> TARGETS_BY_ITEM =
      Map.ofEntries(
          target("ocean_monument_map", "monument", "on_ocean_monument_maps"),
          target("woodland_mansion_map", "mansion", "on_woodland_mansion_maps"),
          target("buried_trial_chambers_map", "trial_chambers", "on_buried_trial_chambers_maps"),
          target("jungle_pyramid_map", "jungle_temple", "on_jungle_pyramid_maps"),
          target("swamp_hut_map", "swamp_hut", "on_swamp_hut_maps"),
          target("desert_village_map", "village_desert", "on_desert_village_maps"),
          target("plains_village_map", "village_plains", "on_plains_village_maps"),
          target("savanna_village_map", "village_savanna", "on_savanna_village_maps"),
          target("snowy_village_map", "village_snowy", "on_snowy_village_maps"),
          target("taiga_village_map", "village_taiga", "on_taiga_village_maps"),
          target("buried_treasure_map", "red_x", "on_treasure_maps"),
          target("buried_ancient_city_map", "ancient_city", "on_ancient_city_maps"),
          target("buried_mineshaft_map", "mineshaft", "on_mineshaft_maps"),
          target("desert_pyramid_map", "desert_pyramid", "on_desert_pyramid_maps"),
          target("warm_ocean_ruins_map", "ocean_ruin_warm", "on_ocean_ruin_warm_maps"));

  // Every camp map is the same item with the same marker. Only the translation key of the name the
  // game gives it says which camp it points to.
  private static final Map<String, String> CAMP_TAGS_BY_NAME_KEY =
      Map.of(
          "filled_map.bamboo_camp_map", "minecraft:on_abandoned_camp_bamboo_jungle",
          "filled_map.birch_forest_camp_map", "minecraft:on_abandoned_camp_birch_forest",
          "filled_map.cherry_grove_camp_map", "minecraft:on_abandoned_camp_cherry_grove",
          "filled_map.dappled_forest_camp_map", "minecraft:on_abandoned_camp_dappled_forest",
          "filled_map.flower_forest_camp_map", "minecraft:on_abandoned_camp_flower_forest",
          "filled_map.pale_garden_camp_map", "minecraft:on_abandoned_camp_pale_garden",
          "filled_map.swamp_camp_map", "minecraft:on_abandoned_camp_swamp",
          "filled_map.windswept_forest_camp_map", "minecraft:on_abandoned_camp_windswept_forest");

  // Before 26.3 every explorer map is a filled_map, and each of these markers is on one kind only.
  private static final String FILLED_MAP_ITEM = "minecraft:filled_map";

  private static final Map<String, String> FILLED_MAP_TAGS_BY_MARKER =
      Map.ofEntries(
          filledMapTag("monument", "on_ocean_explorer_maps"),
          filledMapTag("mansion", "on_woodland_explorer_maps"),
          filledMapTag("trial_chambers", "on_trial_chambers_maps"),
          filledMapTag("jungle_temple", "on_jungle_explorer_maps"),
          filledMapTag("swamp_hut", "on_swamp_explorer_maps"),
          filledMapTag("village_desert", "on_desert_village_maps"),
          filledMapTag("village_plains", "on_plains_village_maps"),
          filledMapTag("village_savanna", "on_savanna_village_maps"),
          filledMapTag("village_snowy", "on_snowy_village_maps"),
          filledMapTag("village_taiga", "on_taiga_village_maps"),
          filledMapTag("red_x", "on_treasure_maps"));

  private ExplorerMaps() {}

  // The tag has no #. nameKey is the translation key of the item's name, not of a name a player
  // gave it.
  public static Optional<String> structureTag(
      String itemId, String markerId, Optional<String> nameKey) {
    if (CAMP_ITEM.equals(itemId) && CAMP_MARKER.equals(markerId)) {
      return nameKey.map(CAMP_TAGS_BY_NAME_KEY::get);
    }
    if (FILLED_MAP_ITEM.equals(itemId)) {
      return Optional.ofNullable(FILLED_MAP_TAGS_BY_MARKER.get(markerId));
    }
    return Optional.ofNullable(TARGETS_BY_ITEM.get(itemId))
        .filter(target -> target.markerId().equals(markerId))
        .map(Target::tag);
  }

  private static Map.Entry<String, Target> target(String item, String marker, String tag) {
    return Map.entry("minecraft:" + item, new Target("minecraft:" + marker, "minecraft:" + tag));
  }

  private static Map.Entry<String, String> filledMapTag(String marker, String tag) {
    return Map.entry("minecraft:" + marker, "minecraft:" + tag);
  }

  private record Target(String markerId, String tag) {}
}
