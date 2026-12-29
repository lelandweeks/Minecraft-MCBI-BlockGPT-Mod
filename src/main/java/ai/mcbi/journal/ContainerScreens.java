package ai.mcbi.journal;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// Which container screens the journal records, and which blocks open each one in 26.4.
public final class ContainerScreens {
  public static final String ENDER_CHEST = "minecraft:ender_chest";

  private static final List<String> SHULKER_BOX_COLORS =
      List.of(
          "",
          "white_",
          "orange_",
          "magenta_",
          "light_blue_",
          "yellow_",
          "lime_",
          "pink_",
          "gray_",
          "light_gray_",
          "cyan_",
          "purple_",
          "blue_",
          "brown_",
          "green_",
          "red_",
          "black_");
  private static final List<String> COPPER_CHEST_STAGES =
      List.of(
          "",
          "exposed_",
          "weathered_",
          "oxidized_",
          "waxed_",
          "waxed_exposed_",
          "waxed_weathered_",
          "waxed_oxidized_");

  private static final Set<String> CHESTS =
      union(
          Set.of("minecraft:chest", "minecraft:trapped_chest"),
          ids(COPPER_CHEST_STAGES, "copper_chest"));
  private static final Map<String, Set<String>> BLOCKS_BY_SCREEN =
      Map.of(
          "minecraft:generic_9x3", union(CHESTS, Set.of("minecraft:barrel", ENDER_CHEST)),
          "minecraft:generic_9x6", CHESTS,
          "minecraft:shulker_box", ids(SHULKER_BOX_COLORS, "shulker_box"),
          "minecraft:hopper", Set.of("minecraft:hopper"),
          "minecraft:generic_3x3", Set.of("minecraft:dispenser", "minecraft:dropper"),
          "minecraft:crafter_3x3", Set.of("minecraft:crafter"),
          "minecraft:furnace", Set.of("minecraft:furnace"),
          "minecraft:blast_furnace", Set.of("minecraft:blast_furnace"),
          "minecraft:smoker", Set.of("minecraft:smoker"),
          "minecraft:brewing_stand", Set.of("minecraft:brewing_stand"));

  private ContainerScreens() {}

  public static boolean fits(String screenId, String blockId) {
    return BLOCKS_BY_SCREEN.getOrDefault(screenId, Set.of()).contains(blockId);
  }

  // The blocks of BLOCKS_BY_SCREEN except the ender chest, which opens the player's own items.
  public static boolean isContainer(String blockId) {
    return !ENDER_CHEST.equals(blockId)
        && BLOCKS_BY_SCREEN.values().stream().anyMatch(blocks -> blocks.contains(blockId));
  }

  // Of any color. A shulker box's item has its block's id.
  static boolean isShulkerBox(String id) {
    return fits("minecraft:shulker_box", id);
  }

  private static Set<String> ids(List<String> prefixes, String name) {
    return Set.copyOf(prefixes.stream().map(prefix -> "minecraft:" + prefix + name).toList());
  }

  private static Set<String> union(Set<String> first, Set<String> second) {
    return Stream.concat(first.stream(), second.stream()).collect(Collectors.toUnmodifiableSet());
  }
}
