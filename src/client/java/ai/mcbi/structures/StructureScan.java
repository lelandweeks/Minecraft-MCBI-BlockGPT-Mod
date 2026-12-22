package ai.mcbi.structures;

import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

final class StructureScan {
  private StructureScan() {}

  // Server thread only.
  static List<FoundStructure> around(ServerPlayer player) {
    final ServerLevel level = player.level();
    final StructurePieceSerializationContext context =
        StructurePieceSerializationContext.fromLevel(level);
    return ChunkStructures.reaching(level, player.chunkPosition()).stream()
        .map(structure -> found(structure, context))
        .toList();
  }

  private static FoundStructure found(
      ReachingStructure structure, StructurePieceSerializationContext context) {
    final boolean isEndCity = EndCityShips.END_CITY.equals(structure.id());
    return new FoundStructure(
        structure.id(), isEndCity && EndCityShips.hasShip(structure.start(), context));
  }
}
