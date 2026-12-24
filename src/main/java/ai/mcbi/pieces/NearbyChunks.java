package ai.mcbi.pieces;

import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.IntPredicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;

// A copy of the blocks in a chunk and the 8 around it, so another thread can read them.
public final class NearbyChunks implements NearbyBlocks {
  private static final int ACROSS = 3;
  private static final int SECTION_SIZE = 16;

  private final int[] kindByBlock;
  private final int chunkMinX;
  private final int chunkMinZ;
  private final int minY;
  private final int sectionsHigh;
  // By x, z, then height. Null for a chunk that is not loaded.
  private final Section[] sections;

  private NearbyChunks(int[] kindByBlock, LevelChunk center) {
    this.kindByBlock = kindByBlock;
    this.chunkMinX = center.getPos().getMinBlockX();
    this.chunkMinZ = center.getPos().getMinBlockZ();
    this.minY = center.getMinY();
    this.sectionsHigh = center.getSectionsCount();
    this.sections = new Section[ACROSS * ACROSS * sectionsHigh];
  }

  // The number of every block of the game, by its place in the game's list.
  public static int[] numberBlocks(BlockKinds kinds) {
    final int[] numbers = new int[BuiltInRegistries.BLOCK.size()];
    BuiltInRegistries.BLOCK.forEach(block ->
        numbers[BuiltInRegistries.BLOCK.getId(block)] =
            kinds.numberOf(BuiltInRegistries.BLOCK.getKey(block).toString()));
    return numbers;
  }

  // On the thread the chunks belong to. loaded gives the chunk that many chunks away in x and z.
  public static NearbyChunks copy(
      int[] kindByBlock,
      LevelChunk center,
      BiFunction<Integer, Integer, Optional<LevelChunk>> loaded) {
    final var copy = new NearbyChunks(kindByBlock, center);
    for (int x = 0; x < ACROSS; x++) {
      for (int z = 0; z < ACROSS; z++) {
        final int column = (x * ACROSS + z) * copy.sectionsHigh;
        loaded.apply(x - 1, z - 1).ifPresent(chunk -> copy.addColumn(chunk, column));
      }
    }
    return copy;
  }

  @Override
  public int chunkMinX() {
    return chunkMinX;
  }

  @Override
  public int chunkMinZ() {
    return chunkMinZ;
  }

  @Override
  public int kindAt(int x, int y, int z) {
    final int fromX = x - chunkMinX + SECTION_SIZE;
    final int fromZ = z - chunkMinZ + SECTION_SIZE;
    final int fromY = y - minY;
    if (fromX < 0
        || fromZ < 0
        || fromY < 0
        || fromX >= ACROSS * SECTION_SIZE
        || fromZ >= ACROSS * SECTION_SIZE
        || fromY >= sectionsHigh * SECTION_SIZE) {
      return BlockKinds.UNKNOWN;
    }
    final Section section =
        sections[
            (fromX / SECTION_SIZE * ACROSS + fromZ / SECTION_SIZE) * sectionsHigh
                + fromY / SECTION_SIZE];
    if (section == null) {
      return BlockKinds.UNKNOWN;
    }
    return section.states() == null
        ? BlockKinds.OTHER
        : kindOf(
            section.states().get(fromX % SECTION_SIZE, fromY % SECTION_SIZE, fromZ % SECTION_SIZE));
  }

  @Override
  public void forEach(IntPredicate isWanted, FoundBlock found) {
    for (int i = 0; i < sections.length; i++) {
      final Section section = sections[i];
      if (section != null
          && section.states() != null
          && section.states().maybeHas(state -> isWanted.test(kindOf(state)))) {
        final int column = i / sectionsHigh;
        final int minX = chunkMinX + (column / ACROSS - 1) * SECTION_SIZE;
        final int minZ = chunkMinZ + (column % ACROSS - 1) * SECTION_SIZE;
        forEach(section, minX, minY + i % sectionsHigh * SECTION_SIZE, minZ, isWanted, found);
      }
    }
  }

  private void forEach(
      Section section, int minX, int minY, int minZ, IntPredicate isWanted, FoundBlock found) {
    for (int y = 0; y < SECTION_SIZE; y++) {
      for (int z = 0; z < SECTION_SIZE; z++) {
        for (int x = 0; x < SECTION_SIZE; x++) {
          final int kind = kindOf(section.states().get(x, y, z));
          if (isWanted.test(kind)) {
            found.accept(minX + x, minY + y, minZ + z, kind);
          }
        }
      }
    }
  }

  // Copies only the sections whose list of block types has one that counts.
  private void addColumn(LevelChunk chunk, int column) {
    final LevelChunkSection[] stored = chunk.getSections();
    for (int i = 0; i < stored.length; i++) {
      final PalettedContainer<BlockState> states = stored[i].getStates();
      sections[column + i] =
          states.maybeHas(state -> kindOf(state) != BlockKinds.OTHER)
              ? new Section(states.copy())
              : Section.PLAIN;
    }
  }

  private int kindOf(BlockState state) {
    return kindByBlock[BuiltInRegistries.BLOCK.getId(state.getBlock())];
  }

  // states is null when no piece has a block of the section.
  private record Section(PalettedContainer<BlockState> states) {
    static final Section PLAIN = new Section(null);
  }
}
