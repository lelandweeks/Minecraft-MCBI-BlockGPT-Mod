package ai.mcbi.journal;

import ai.mcbi.port.GameCalls;
import ai.mcbi.structures.ChunkStructures;
import ai.mcbi.structures.EndCityShips;
import ai.mcbi.structures.ReachingStructure;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

final class StructureSightings {
  private StructureSightings() {}

  // Server thread only.
  static List<StructureSighting> reaching(
      MinecraftServer server, ChunkPosition position, Instant seenAt) {
    final ServerLevel level =
        server.getLevel(
            ResourceKey.create(Registries.DIMENSION, Identifier.parse(position.dimension())));
    if (level == null) {
      return List.of();
    }
    final String dimension = level.dimension().identifier().toString();
    final StructurePieceSerializationContext context =
        StructurePieceSerializationContext.fromLevel(level);
    return ChunkStructures.reaching(level, new ChunkPos(position.x(), position.z())).stream()
        .map(structure -> sighting(structure, dimension, seenAt, context))
        .toList();
  }

  private static StructureSighting sighting(
      ReachingStructure structure,
      String dimension,
      Instant seenAt,
      StructurePieceSerializationContext context) {
    final StructureStart start = structure.start();
    final BoundingBox box = start.getBoundingBox();
    final Optional<Boolean> hasShip =
        EndCityShips.END_CITY.equals(structure.id())
            ? Optional.of(EndCityShips.hasShip(start, context))
            : Optional.empty();
    return new StructureSighting(
        seenAt,
        structure.id(),
        dimension,
        GameCalls.chunkX(start.getChunkPos()),
        GameCalls.chunkZ(start.getChunkPos()),
        new BlockBox(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()),
        hasShip);
  }
}
