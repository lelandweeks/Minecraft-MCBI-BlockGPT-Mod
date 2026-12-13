package ai.mcbi.journal;

// x and z are chunk coordinates, not block coordinates.
public record ChunkPosition(String dimension, int x, int z) {}
