package ai.mcbi.structures;

import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.structures.EndCityPieces;

final class StructureScan {
  private static final String END_CITY = "minecraft:end_city";

  // The template EndCityPieces builds the ship from; a piece's saved tag keeps its template's name.
  private static final String SHIP_TEMPLATE = "ship";
  private static final String TEMPLATE_TAG = "Template";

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
    final boolean isEndCity = END_CITY.equals(structure.id());
    return new FoundStructure(structure.id(), isEndCity && hasShip(structure.start(), context));
  }

  private static boolean hasShip(StructureStart start, StructurePieceSerializationContext context) {
    return start.getPieces().stream()
        .anyMatch(piece ->
            piece instanceof EndCityPieces.EndCityPiece
                && SHIP_TEMPLATE.equals(piece.createTag(context).getStringOr(TEMPLATE_TAG, "")));
  }
}
