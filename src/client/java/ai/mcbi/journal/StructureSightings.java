package ai.mcbi.journal;

import it.unimi.dsi.fastutil.longs.LongSet;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

final class StructureSightings {
  private StructureSightings() {}

  // Server thread only. Empty when the server has since unloaded the chunk, so nothing is read from
  // disk for it.
  static List<StructureSighting> reaching(
      MinecraftServer server, ChunkPosition position, Instant seenAt) {
    final ServerLevel level =
        server.getLevel(
            ResourceKey.create(Registries.DIMENSION, Identifier.parse(position.dimension())));
    if (level == null || !level.getChunkSource().hasChunk(position.x(), position.z())) {
      return List.of();
    }
    final var chunk = new ChunkPos(position.x(), position.z());
    final BoundingBox column =
        new BoundingBox(
            chunk.getMinBlockX(),
            level.getMinY(),
            chunk.getMinBlockZ(),
            chunk.getMaxBlockX(),
            level.getMaxY(),
            chunk.getMaxBlockZ());
    // A reference only says the start's whole box covers the chunk; its pieces may not.
    final Map<Structure, LongSet> references =
        level.structureManager().getAllStructuresAt(chunk.getWorldPosition());
    final Registry<Structure> registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
    final String dimension = level.dimension().identifier().toString();
    final List<StructureSighting> found = new ArrayList<>();
    for (Map.Entry<Structure, LongSet> reference : references.entrySet()) {
      final String id = registry.getKey(reference.getKey()).toString();
      for (StructureStart start :
          startsReaching(level, reference.getKey(), reference.getValue(), column)) {
        found.add(sighting(id, dimension, start, seenAt));
      }
    }
    return found;
  }

  private static List<StructureStart> startsReaching(
      ServerLevel level, Structure structure, LongSet starts, BoundingBox column) {
    final List<StructureStart> reaching = new ArrayList<>();
    level
        .structureManager()
        .fillStartsForStructure(
            structure,
            starts,
            start -> {
              if (hasPieceIn(start, column)) {
                reaching.add(start);
              }
            });
    return reaching;
  }

  private static boolean hasPieceIn(StructureStart start, BoundingBox column) {
    return start.getPieces().stream().anyMatch(piece -> piece.getBoundingBox().intersects(column));
  }

  private static StructureSighting sighting(
      String id, String dimension, StructureStart start, Instant seenAt) {
    final BoundingBox box = start.getBoundingBox();
    return new StructureSighting(
        seenAt,
        id,
        dimension,
        start.getChunkPos().x(),
        start.getChunkPos().z(),
        new BlockBox(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()));
  }
}
