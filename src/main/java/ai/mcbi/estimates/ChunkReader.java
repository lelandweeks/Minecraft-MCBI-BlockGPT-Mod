package ai.mcbi.estimates;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

// Counts the blocks the rules look for in a chunk the game holds.
public final class ChunkReader {
  private final Set<Block> wanted;

  private ChunkReader(Set<Block> wanted) {
    this.wanted = Set.copyOf(wanted);
  }

  // An older game lacks some of the blocks. Those are left out.
  public static ChunkReader of(Set<String> blockIds) {
    return new ChunkReader(
        blockIds.stream()
            .flatMap(id -> BuiltInRegistries.BLOCK.getOptional(Identifier.parse(id)).stream())
            .collect(Collectors.toSet()));
  }

  public ChunkContents read(LevelChunk chunk) {
    final Map<Block, Map<Integer, Integer>> counts = new HashMap<>();
    final Set<String> biomes = new HashSet<>();
    final LevelChunkSection[] sections = chunk.getSections();
    for (int i = 0; i < sections.length; i++) {
      sections[i].getBiomes().getAll(biome -> biomes.add(biome.getRegisteredName()));
      // Reads only the section's list of block types.
      if (sections[i].maybeHas(state -> wanted.contains(state.getBlock()))) {
        count(
            sections[i],
            SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i)),
            counts);
      }
    }
    final Map<String, Map<Integer, Integer>> blocks = new HashMap<>();
    counts.forEach((block, heights) -> blocks.put(id(block), heights));
    return new ChunkContents(
        chunk.getLevel().dimensionTypeRegistration().getRegisteredName(), biomes, blocks);
  }

  private void count(
      LevelChunkSection section, int height, Map<Block, Map<Integer, Integer>> counts) {
    section
        .getStates()
        .count((state, count) -> {
          if (wanted.contains(state.getBlock())) {
            counts
                .computeIfAbsent(state.getBlock(), block -> new HashMap<>())
                .merge(height, count, Integer::sum);
          }
        });
  }

  private static String id(Block block) {
    return BuiltInRegistries.BLOCK.getKey(block).toString();
  }
}
