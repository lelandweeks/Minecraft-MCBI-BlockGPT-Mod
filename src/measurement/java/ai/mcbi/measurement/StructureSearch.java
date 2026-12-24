package ai.mcbi.measurement;

import ai.mcbi.Mcbi;
import ai.mcbi.port.GameCalls;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

// Finds structures in a new world, from random places.
final class StructureSearch {
  // Chosen: 24,000 blocks, the reach of the stronghold rings, so strongholds can be met.
  private static final int CHUNKS_FROM_ORIGIN = 1500;

  // Chosen: enough places to search from to find a rare structure, without searching for minutes.
  private static final int SEARCHES_PER_STRUCTURE = 12;

  // The search radius /locate uses.
  private static final int SEARCH_RADIUS = 100;

  private final Random random;

  StructureSearch(Random random) {
    this.random = random;
  }

  ChunkPos randomChunk() {
    return new ChunkPos(
        random.nextInt(-CHUNKS_FROM_ORIGIN, CHUNKS_FROM_ORIGIN),
        random.nextInt(-CHUNKS_FROM_ORIGIN, CHUNKS_FROM_ORIGIN));
  }

  static boolean generatesIn(ServerLevel level, Holder<Structure> structure) {
    return !level
        .getChunkSource()
        .getGeneratorState()
        .getPlacementsForStructure(structure)
        .isEmpty();
  }

  Collection<StructureStart> find(ServerLevel level, Holder<Structure> structure, int wanted) {
    final Map<ChunkPos, StructureStart> found = new HashMap<>();
    for (int i = 0; i < SEARCHES_PER_STRUCTURE && found.size() < wanted; i++) {
      final BlockPos from = randomChunk().getWorldPosition();
      final var nearest =
          level
              .getChunkSource()
              .getGenerator()
              .findNearestMapStructure(
                  level, HolderSet.direct(structure), from, SEARCH_RADIUS, false);
      if (nearest != null) {
        final ChunkPos chunk = GameCalls.chunkContaining(nearest.getFirst());
        found.put(chunk, startIn(level, chunk, structure.value()));
      }
    }
    if (found.size() < wanted) {
      Mcbi.LOGGER.warn("Found {} of {} {}", found.size(), wanted, structure.getRegisteredName());
    }
    return found.values();
  }

  private static StructureStart startIn(ServerLevel level, ChunkPos chunk, Structure structure) {
    return level
        .getChunkSource()
        .getChunk(
            GameCalls.chunkX(chunk), GameCalls.chunkZ(chunk), ChunkStatus.STRUCTURE_STARTS, true)
        .getStartForStructure(structure);
  }

  static List<ChunkPos> chunksOf(StructurePiece piece) {
    final BoundingBox box = piece.getBoundingBox();
    return ChunkPos.rangeClosed(
            new ChunkPos(
                SectionPos.blockToSectionCoord(box.minX()),
                SectionPos.blockToSectionCoord(box.minZ())),
            new ChunkPos(
                SectionPos.blockToSectionCoord(box.maxX()),
                SectionPos.blockToSectionCoord(box.maxZ())))
        .toList();
  }
}
