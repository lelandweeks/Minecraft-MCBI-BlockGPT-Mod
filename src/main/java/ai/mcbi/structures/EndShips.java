package ai.mcbi.structures;

import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.structures.EndCityPieces;

// End City and End Ship share one structure id; a city whose pieces include the ship is an End
// Ship.
public final class EndShips {
  public static final String END_CITY = "minecraft:end_city";

  // The template EndCityPieces builds the ship from; a piece's saved tag keeps its template's name.
  private static final String SHIP_TEMPLATE = "ship";
  private static final String TEMPLATE_TAG = "Template";

  private EndShips() {}

  // Server thread only.
  public static boolean hasShip(StructureStart start, StructurePieceSerializationContext context) {
    return start.getPieces().stream()
        .anyMatch(piece ->
            piece instanceof EndCityPieces.EndCityPiece
                && SHIP_TEMPLATE.equals(piece.createTag(context).getStringOr(TEMPLATE_TAG, "")));
  }
}
