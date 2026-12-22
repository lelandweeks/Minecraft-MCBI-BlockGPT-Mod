package ai.mcbi.answers;

import ai.mcbi.journal.LocatedStructure;
import ai.mcbi.journal.StructureSighting;
import ai.mcbi.structures.FoundStructure;
import ai.mcbi.structures.StructureKind;
import ai.mcbi.structures.StructureNames;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class ListedStructures {
  // Set by the game.
  private static final int CHUNK_SIZE = 16;

  // The locate_offset of a structure's set, which /locate adds to the start chunk's corner. In the
  // game's 26.4 data only buried_treasures has one; the journal does not record a data pack's.
  private static final Map<String, LocateOffset> LOCATE_OFFSETS =
      Map.of("minecraft:buried_treasure", new LocateOffset(9, 9));
  private static final LocateOffset NO_OFFSET = new LocateOffset(0, 0);

  private ListedStructures() {}

  // Leaves out a located structure the journal has seen, and one located twice as the same kind.
  public static List<ListedStructure> combine(
      List<StructureSighting> seen, List<LocatedStructure> located, StructureNames names) {
    final List<ListedStructure> listed = new ArrayList<>();
    seen.forEach(structure -> listed.add(fromSeen(structure, names)));
    final Map<Position, ListedStructure> unseen = new LinkedHashMap<>();
    for (LocatedStructure structure : located) {
      if (!isSeen(structure, seen)) {
        final ListedStructure found = fromLocated(structure, names);
        unseen.putIfAbsent(
            new Position(found.kind(), found.dimension(), found.x(), found.z()), found);
      }
    }
    listed.addAll(unseen.values());
    return listed;
  }

  // An End City without ship information yet is counted as an End City.
  private static ListedStructure fromSeen(StructureSighting structure, StructureNames names) {
    final LocateOffset offset = LOCATE_OFFSETS.getOrDefault(structure.id(), NO_OFFSET);
    return new ListedStructure(
        names.kindOf(new FoundStructure(structure.id(), structure.hasShip().orElse(false))),
        structure.dimension(),
        structure.startChunkX() * CHUNK_SIZE + offset.x(),
        structure.startChunkZ() * CHUNK_SIZE + offset.z(),
        Optional.of(structure.box()),
        Optional.empty());
  }

  private static ListedStructure fromLocated(LocatedStructure structure, StructureNames names) {
    return new ListedStructure(
        names.kindOfIdOrTag(structure.id()),
        structure.dimension(),
        structure.x(),
        structure.z(),
        Optional.empty(),
        Optional.of(structure.source()));
  }

  private static boolean isSeen(LocatedStructure located, List<StructureSighting> seen) {
    final int chunkX = Math.floorDiv(located.x(), CHUNK_SIZE);
    final int chunkZ = Math.floorDiv(located.z(), CHUNK_SIZE);
    return seen.stream()
        .anyMatch(structure ->
            structure.dimension().equals(located.dimension())
                && structure.startChunkX() == chunkX
                && structure.startChunkZ() == chunkZ
                && StructureNames.canBe(located.id(), structure.id()));
  }

  private record Position(StructureKind kind, String dimension, int x, int z) {}

  private record LocateOffset(int x, int z) {}
}
