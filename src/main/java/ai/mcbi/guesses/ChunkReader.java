package ai.mcbi.guesses;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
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
    final Map<Block, Integer> counts = new HashMap<>();
    final Set<String> biomes = new HashSet<>();
    for (LevelChunkSection section : chunk.getSections()) {
      section.getBiomes().getAll(biome -> biomes.add(biome.getRegisteredName()));
      // Reads only the section's list of block types.
      if (section.maybeHas(state -> wanted.contains(state.getBlock()))) {
        count(section, counts);
      }
    }
    final Map<String, Integer> blocks = new HashMap<>();
    counts.forEach((block, count) -> blocks.put(id(block), count));
    return new ChunkContents(chunk.getLevel().dimension().identifier().toString(), biomes, blocks);
  }

  private void count(LevelChunkSection section, Map<Block, Integer> counts) {
    section
        .getStates()
        .count((state, count) -> {
          if (wanted.contains(state.getBlock())) {
            counts.merge(state.getBlock(), count, Integer::sum);
          }
        });
  }

  private static String id(Block block) {
    return BuiltInRegistries.BLOCK.getKey(block).toString();
  }
}
