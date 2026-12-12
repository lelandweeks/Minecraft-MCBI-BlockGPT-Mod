package ai.mcbi.structures;

import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.structures.EndCityPieces;

/**
 * Reads the structures whose saved references include the player's chunk, from the integrated
 * server's own world. Never from the seed.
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
    final Registry<Structure> registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
    final Map<Structure, LongSet> references =
        level.structureManager().getAllStructuresAt(player.chunkPosition().getWorldPosition());
    final List<FoundStructure> found = new ArrayList<>();
    for (Map.Entry<Structure, LongSet> reference : references.entrySet()) {
      final Identifier id = registry.getKey(reference.getKey());
      if (END_CITY.equals(id)) {
        found.addAll(endCities(level, reference.getKey(), reference.getValue()));
      } else {
        found.add(new FoundStructure(id.toString(), false));
      }
    }
    return found;
  }

  /** Each End City the references point to, which the seed map splits by whether it has a ship. */
  private static List<FoundStructure> endCities(
      ServerLevel level, Structure structure, LongSet starts) {
    final StructurePieceSerializationContext context =
        StructurePieceSerializationContext.fromLevel(level);
    final List<FoundStructure> cities = new ArrayList<>();
    level
        .structureManager()
        .fillStartsForStructure(
            structure,
            starts,
            start -> cities.add(new FoundStructure(END_CITY.toString(), hasShip(start, context))));
    // A reference whose start cannot be read is still a city touching the chunk.
    return cities.isEmpty() ? List.of(new FoundStructure(END_CITY.toString(), false)) : cities;
  }

  private static boolean hasShip(StructureStart start, StructurePieceSerializationContext context) {
    return start.getPieces().stream()
        .anyMatch(piece ->
            piece instanceof EndCityPieces.EndCityPiece
                && SHIP_TEMPLATE.equals(piece.createTag(context).getStringOr(TEMPLATE_TAG, "")));
  }
}
