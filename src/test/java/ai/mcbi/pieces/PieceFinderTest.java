package ai.mcbi.pieces;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PieceFinderTest {
  private static final String OVERWORLD = "minecraft:overworld";
  private static final PieceNeed NEED = new PieceNeed(Set.of(OVERWORLD), 0.8, 2);

  private final BlockKinds kinds = BlockKinds.load();
  private final PieceFinder finder = new PieceFinder(kinds, List.of(hut()), Map.of("hut", NEED));

  @Test
  void findsAPieceTurnedAndMirrored() {
    final var turned = new PlacedBlocks(kinds);
    hut()
        .blocks()
        .forEach(block -> turned.put(3 - block.z(), block.y(), 5 - block.x(), block.id()));
    assertEquals(16, best(turned).right());
  }

  @Test
  void findsAPieceWithAFewBlocksChanged() {
    final PlacedBlocks world = built();
    world.put(0, 0, 0, "minecraft:diamond_block");
    world.put(1, 0, 0, "minecraft:diamond_block");
    assertEquals(14, best(world).right());
  }

  @Test
  void doesNotFindAPieceWithManyBlocksChanged() {
    final PlacedBlocks world = built();
    for (int x = 0; x < 4; x++) {
      world.put(x, 0, 0, "minecraft:diamond_block");
      world.put(x, 1, 0, "minecraft:diamond_block");
    }
    assertTrue(finder.find(world, OVERWORLD).isEmpty());
  }

  @Test
  void aBlockTheGameSwapsCountsAsTheSame() {
    final PlacedBlocks world = built();
    for (int x = 0; x < 4; x++) {
      world.put(x, 0, 0, "minecraft:infested_stone_bricks");
      world.put(x, 1, 0, "minecraft:cracked_stone_bricks");
    }
    assertEquals(16, best(world).right());
  }

  @Test
  void aBlockServersFakeCountsNeitherWay() {
    final PlacedBlocks world = built();
    for (int x = 0; x < 4; x++) {
      world.put(x, 0, 0, "minecraft:diamond_ore");
    }
    final PieceMatch match = best(world);
    assertEquals(12, match.right());
    assertEquals(12, match.compared());
  }

  @Test
  void aPieceNeedsItsKindsOfBlock() {
    final var strict =
        new PieceFinder(
            kinds, List.of(hut()), Map.of("hut", new PieceNeed(Set.of(OVERWORLD), 0.8, 4)));
    assertTrue(strict.find(built(), OVERWORLD).isEmpty());
  }

  // The hut is close to its own mirror image, which is found as well.
  private PieceMatch best(PlacedBlocks world) {
    return finder.find(world, OVERWORLD).stream()
        .max(Comparator.comparingInt(PieceMatch::right))
        .orElseThrow();
  }

  // 4 blocks long, 2 high and 2 deep.
  private static Piece hut() {
    final List<PieceBlock> blocks = new ArrayList<>();
    blocks.add(new PieceBlock(2, 1, 1, "minecraft:lectern"));
    for (int x = 0; x < 4; x++) {
      for (int y = 0; y < 2; y++) {
        blocks.add(new PieceBlock(x, y, 0, "minecraft:stone_bricks"));
        if (x != 2 || y != 1) {
          blocks.add(new PieceBlock(x, y, 1, "minecraft:oak_planks"));
        }
      }
    }
    return new Piece("hut", "hut", 4, 2, 2, blocks);
  }

  private PlacedBlocks built() {
    final var world = new PlacedBlocks(kinds);
    hut().blocks().forEach(block -> world.put(block.x(), block.y(), block.z(), block.id()));
    return world;
  }
}
