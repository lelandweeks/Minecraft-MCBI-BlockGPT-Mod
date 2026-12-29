package ai.mcbi.pieces;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntPredicate;

// Blocks put in place one by one, around the chunk at 0, 0. The rest is stone.
final class PlacedBlocks implements NearbyBlocks {
  private final BlockKinds kinds;
  private final Map<List<Integer>, String> blocks = new HashMap<>();

  PlacedBlocks(BlockKinds kinds) {
    this.kinds = kinds;
  }

  void put(int x, int y, int z, String id) {
    blocks.put(List.of(x, y, z), id);
  }

  @Override
  public int chunkMinX() {
    return 0;
  }

  @Override
  public int chunkMinZ() {
    return 0;
  }

  @Override
  public int kindAt(int x, int y, int z) {
    return kinds.numberOf(blocks.getOrDefault(List.of(x, y, z), "minecraft:stone"));
  }

  @Override
  public void forEach(IntPredicate isWanted, FoundBlock found) {
    blocks.forEach((place, id) -> {
      final int kind = kinds.numberOf(id);
      if (isWanted.test(kind)) {
        found.accept(place.get(0), place.get(1), place.get(2), kind);
      }
    });
  }
}
