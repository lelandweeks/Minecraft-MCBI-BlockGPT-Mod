package ai.mcbi.journal;

import ai.mcbi.structures.StructureNames;
import java.time.Instant;

// A structure the game named. id is a structure id or a tag with its #; x and z are the block
// position /locate shows for it.
public record LocatedStructure(
    Instant time, String id, String dimension, int x, int z, LocateSource source)
    implements JournalEvent {
  // Set by the game.
  private static final int CHUNK_SIZE = 16;

  // Whether the structure the game named is this one.
  public boolean isSameAs(StructureSighting seen) {
    return seen.dimension().equals(dimension)
        && seen.startChunkX() == Math.floorDiv(x, CHUNK_SIZE)
        && seen.startChunkZ() == Math.floorDiv(z, CHUNK_SIZE)
        && StructureNames.canBe(id, seen.id());
  }
}
