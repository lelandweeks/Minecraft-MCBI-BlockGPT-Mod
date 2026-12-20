package ai.mcbi.structures;

import ai.mcbi.port.GameCalls;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

public final class ChunkStructures {
  private ChunkStructures() {}

  // Server thread only. Empty when the server does not have the chunk loaded, so nothing is read
  // from disk for it.
  public static List<ReachingStructure> reaching(ServerLevel level, ChunkPos chunk) {
    if (!level.getChunkSource().hasChunk(GameCalls.chunkX(chunk), GameCalls.chunkZ(chunk))) {
      return List.of();
    }
    // A reference only says the start's whole box covers the chunk; its pieces may not.
    final Map<Structure, LongSet> references =
        level.structureManager().getAllStructuresAt(chunk.getWorldPosition());
    final Registry<Structure> registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
    final List<ReachingStructure> found = new ArrayList<>();
    for (Map.Entry<Structure, LongSet> reference : references.entrySet()) {
      final String id = registry.getKey(reference.getKey()).toString();
      for (StructureStart start :
          startsReaching(level, reference.getKey(), reference.getValue(), chunk)) {
        found.add(new ReachingStructure(id, start));
      }
    }
    return found;
  }

  static boolean reaches(List<StructurePiece> pieces, ChunkPos chunk, LevelHeightAccessor heights) {
    final BoundingBox column =
        new BoundingBox(
            chunk.getMinBlockX(),
            heights.getMinY(),
            chunk.getMinBlockZ(),
            chunk.getMaxBlockX(),
            heights.getMaxY(),
            chunk.getMaxBlockZ());
    return pieces.stream().anyMatch(piece -> piece.getBoundingBox().intersects(column));
  }

  private static List<StructureStart> startsReaching(
      ServerLevel level, Structure structure, LongSet starts, ChunkPos chunk) {
    final List<StructureStart> reaching = new ArrayList<>();
    level
        .structureManager()
        .fillStartsForStructure(
            structure,
            starts,
            start -> {
              if (reaches(start.getPieces(), chunk, level)) {
                reaching.add(start);
              }
            });
    return reaching;
  }
}
