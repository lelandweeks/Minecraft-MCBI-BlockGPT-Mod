package ai.mcbi.journal;

// Tells one structure in a world from every other.
record StructureKey(String id, String dimension, int startChunkX, int startChunkZ) {
  static StructureKey of(StructureSighting sighting) {
    return new StructureKey(
        sighting.id(), sighting.dimension(), sighting.startChunkX(), sighting.startChunkZ());
  }
}
