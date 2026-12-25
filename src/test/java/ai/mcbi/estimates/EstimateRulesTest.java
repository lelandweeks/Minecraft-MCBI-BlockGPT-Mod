package ai.mcbi.estimates;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ai.mcbi.structures.StructureNames;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class EstimateRulesTest {
  private static final EstimateRules RULES = EstimateRules.load();
  private static final StructureNames NAMES = StructureNames.load();

  // The hidden-blocks lists of Paper's anti-xray, its defaults and its recommended settings for
  // every engine mode, read at docs.papermc.io on 2026-12-23. A server sends these as false blocks.
  private static final Set<String> FAKED_BY_SERVERS =
      Set.of(
          "minecraft:air",
          "minecraft:ancient_debris",
          "minecraft:bone_block",
          "minecraft:chest",
          "minecraft:clay",
          "minecraft:coal_ore",
          "minecraft:copper_ore",
          "minecraft:deepslate_coal_ore",
          "minecraft:deepslate_copper_ore",
          "minecraft:deepslate_diamond_ore",
          "minecraft:deepslate_emerald_ore",
          "minecraft:deepslate_gold_ore",
          "minecraft:deepslate_iron_ore",
          "minecraft:deepslate_lapis_ore",
          "minecraft:deepslate_redstone_ore",
          "minecraft:diamond_ore",
          "minecraft:emerald_ore",
          "minecraft:ender_chest",
          "minecraft:glowstone",
          "minecraft:gold_ore",
          "minecraft:iron_ore",
          "minecraft:lapis_ore",
          "minecraft:magma_block",
          "minecraft:mossy_cobblestone",
          "minecraft:nether_bricks",
          "minecraft:nether_gold_ore",
          "minecraft:nether_quartz_ore",
          "minecraft:obsidian",
          "minecraft:polished_blackstone_bricks",
          "minecraft:raw_copper_block",
          "minecraft:raw_iron_block",
          "minecraft:redstone_ore");

  // A survival player can neither get nor place these.
  private static final Set<String> NEVER_PLACED_BY_PLAYERS =
      Set.of(
          "minecraft:end_portal_frame",
          "minecraft:reinforced_deepslate",
          "minecraft:suspicious_gravel",
          "minecraft:suspicious_sand",
          "minecraft:trial_spawner",
          "minecraft:vault");

  @Test
  void everyRuleIsForAKindInTheStack() {
    for (String key : RULES.keys()) {
      assertTrue(NAMES.groupByKey(key).isPresent(), key);
    }
  }

  @Test
  void noRuleCountsABlockThatServersFake() {
    assertTrue(Collections.disjoint(RULES.blocks(), FAKED_BY_SERVERS));
  }

  @Test
  void oneKindOfBlockIsEnoughOnlyWhenPlayersCannotPlaceIt() {
    for (EstimateRule rule : RULES.rules()) {
      for (List<Sign> together : rule.anyOf()) {
        assertTrue(
            needsTwoKinds(together) || isUnplaceable(together) || isFortressFence(rule, together),
            rule.key() + together);
      }
    }
  }

  @Test
  void aStructureIsEstimatedFromItsSigns() {
    for (EstimateRule rule : RULES.rules()) {
      for (List<Sign> together : rule.anyOf()) {
        assertEquals(Set.of(rule.key()), RULES.estimate(chunkWith(rule, together)));
      }
    }
  }

  @Test
  void aStructureIsNotEstimatedWithOneSignMissing() {
    for (EstimateRule rule : RULES.rules()) {
      for (List<Sign> together : rule.anyOf()) {
        for (Sign missing : together) {
          final List<Sign> rest = together.stream().filter(sign -> sign != missing).toList();
          assertEquals(Set.of(), RULES.estimate(chunkWith(rule, rest)), rule.key() + missing);
        }
      }
    }
  }

  @Test
  void aStructureIsNotEstimatedInAnotherTypeOfDimension() {
    for (EstimateRule rule : RULES.rules()) {
      final ChunkContents chunk = chunkWith(rule, rule.anyOf().getFirst());
      assertEquals(
          Set.of(),
          RULES.estimate(new ChunkContents("server:own_type", chunk.biomes(), chunk.blocks())));
    }
  }

  @Test
  void aMonsterRoomPointsToNothing() {
    for (String dimensionType : List.of("minecraft:overworld", "minecraft:the_nether")) {
      final var room =
          new ChunkContents(
              dimensionType,
              Set.of("minecraft:plains"),
              Map.of(
                  "minecraft:spawner", Map.of(16, 1),
                  "minecraft:cobblestone", Map.of(16, 80),
                  "minecraft:mossy_cobblestone", Map.of(16, 60),
                  "minecraft:chest", Map.of(16, 2)));
      assertEquals(Set.of(), RULES.estimate(room));
    }
  }

  @Test
  void aSignCountsOnlyBlocksInItsHeights() {
    final var chunk =
        new ChunkContents(
            "minecraft:overworld", Set.of(), Map.of("minecraft:rail", Map.of(-16, 2, 0, 3, 16, 4)));
    assertTrue(new Sign(List.of("minecraft:rail"), 9, null, null).isIn(chunk));
    assertTrue(new Sign(List.of("minecraft:rail"), 3, 0, 16).isIn(chunk));
    assertFalse(new Sign(List.of("minecraft:rail"), 4, 0, 16).isIn(chunk));
  }

  @Test
  void heightsAreWholeSections() {
    RULES.rules().stream()
        .flatMap(rule -> rule.anyOf().stream())
        .flatMap(List::stream)
        .forEach(sign -> assertTrue(isSectionEdge(sign.minY()) && isSectionEdge(sign.maxY())));
  }

  // Exactly as many of each sign's first block as it needs, in a section where it counts.
  private static ChunkContents chunkWith(EstimateRule rule, List<Sign> signs) {
    final Map<String, Map<Integer, Integer>> blocks = new HashMap<>();
    for (Sign sign : signs) {
      final int height = sign.maxY() == Integer.MAX_VALUE ? 0 : sign.maxY() - 16;
      blocks.put(sign.blocks().getFirst(), Map.of(height, sign.atLeast()));
    }
    return new ChunkContents(rule.dimensionTypes().iterator().next(), rule.biomes(), blocks);
  }

  // The one exception. Players can place these fences, but in the 95,096 chunks that players of a
  // long-played world spent time in, none stood outside a fortress, and counting them finds 88% of
  // the fortress chunks instead of 79%.
  private static boolean isFortressFence(EstimateRule rule, List<Sign> together) {
    return rule.key().equals("nether-fortress")
        && together.stream()
            .allMatch(sign -> sign.blocks().equals(List.of("minecraft:nether_brick_fence")));
  }

  private static boolean isSectionEdge(int height) {
    return height == Integer.MIN_VALUE || height == Integer.MAX_VALUE || height % 16 == 0;
  }

  private static boolean needsTwoKinds(List<Sign> together) {
    for (int i = 0; i < together.size(); i++) {
      final Set<String> others = new HashSet<>();
      for (int j = 0; j < together.size(); j++) {
        if (j != i) {
          others.addAll(together.get(j).blocks());
        }
      }
      if (Collections.disjoint(others, together.get(i).blocks()) && !others.isEmpty()) {
        return true;
      }
    }
    return false;
  }

  private static boolean isUnplaceable(List<Sign> together) {
    assertFalse(together.isEmpty());
    return together.stream().anyMatch(sign -> NEVER_PLACED_BY_PLAYERS.containsAll(sign.blocks()));
  }
}
