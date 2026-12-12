package ai.mcbi.structures;

import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.structures.EndCityPieces;

/**
 * Reads the structures with a piece in the player's chunk column, from the integrated server's own
 * world. Never from the seed.
 */
final class StructureScan {
  private static final Identifier END_CITY = Identifier.withDefaultNamespace("end_city");

  // The template EndCityPieces builds the ship from; a piece's saved tag keeps its template's name.
  private static final String SHIP_TEMPLATE = "ship";
  private static final String TEMPLATE_TAG = "Template";

  private StructureScan() {}

  /** Call on the server thread only. */
  static List<FoundStructure> around(ServerPlayer player) {
    final ServerLevel level = player.level();
    final ChunkPos chunk = player.chunkPosition();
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
    final List<FoundStructure> found = new ArrayList<>();
    for (Map.Entry<Structure, LongSet> reference : references.entrySet()) {
      found.addAll(reaching(level, reference.getKey(), reference.getValue(), column));
    }
    return found;
  }

  private static List<FoundStructure> reaching(
      ServerLevel level, Structure structure, LongSet starts, BoundingBox column) {
    final Identifier id =
        level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getKey(structure);
    final boolean isEndCity = END_CITY.equals(id);
    final StructurePieceSerializationContext context =
        StructurePieceSerializationContext.fromLevel(level);
    final List<FoundStructure> found = new ArrayList<>();
    level
        .structureManager()
        .fillStartsForStructure(
            structure,
            starts,
            start -> {
              if (hasPieceIn(start, column)) {
                found.add(new FoundStructure(id.toString(), isEndCity && hasShip(start, context)));
              }
            });
    return found;
  }

  private static boolean hasPieceIn(StructureStart start, BoundingBox column) {
    return start.getPieces().stream().anyMatch(piece -> piece.getBoundingBox().intersects(column));
  }

  private static boolean hasShip(StructureStart start, StructurePieceSerializationContext context) {
    return start.getPieces().stream()
        .anyMatch(piece ->
            piece instanceof EndCityPieces.EndCityPiece
                && SHIP_TEMPLATE.equals(piece.createTag(context).getStringOr(TEMPLATE_TAG, "")));
  }
}
