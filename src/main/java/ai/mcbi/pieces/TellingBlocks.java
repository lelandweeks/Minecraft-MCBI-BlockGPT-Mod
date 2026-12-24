package ai.mcbi.pieces;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

// Picks the blocks of a piece that are compared with the world.
public final class TellingBlocks {
  // Chosen: enough that a changed block moves the share by less than 1%.
  private static final int BLOCKS = 160;

  // Chosen: a piece wider than the loaded chunks shows only in part, so it needs more.
  private static final int COLUMNS_PER_BLOCK = 4;

  private TellingBlocks() {}

  // One block of each kind in turn, the rarest kind first, so that the first few already tell the
  // piece from most others.
  public static List<PieceBlock> pick(
      BlockKinds kinds, List<PieceBlock> all, int sizeX, int sizeZ) {
    final Map<String, List<PieceBlock>> byKind = new TreeMap<>();
    all.stream()
        .filter(block -> kinds.isTelling(block.id()))
        .forEach(block ->
            byKind.computeIfAbsent(kinds.kindOf(block.id()), kind -> new ArrayList<>()).add(block));
    final List<Deque<PieceBlock>> left = new ArrayList<>();
    byKind.values().stream()
        .sorted(Comparator.comparingInt(List::size))
        .forEach(blocks -> left.add(new ArrayDeque<>(spread(blocks))));
    final int wanted = Math.max(BLOCKS, sizeX * sizeZ / COLUMNS_PER_BLOCK);
    final List<PieceBlock> picked = new ArrayList<>();
    while (!left.isEmpty() && picked.size() < wanted) {
      left.forEach(blocks -> picked.add(blocks.removeFirst()));
      left.removeIf(Deque::isEmpty);
    }
    return picked.subList(0, Math.min(picked.size(), wanted));
  }

  // The same mixed order on every start, so neighboring blocks are not picked together.
  private static List<PieceBlock> spread(List<PieceBlock> blocks) {
    return blocks.stream().sorted(Comparator.comparingInt(TellingBlocks::mixed)).toList();
  }

  private static int mixed(PieceBlock block) {
    // Any large odd numbers mix the places well.
    int mixed = block.x() * 0x9E3779B1 + block.y() * 0x85EBCA6B + block.z() * 0xC2B2AE35;
    mixed ^= mixed >>> 15;
    return mixed * 0x27D4EB2F;
  }
}
