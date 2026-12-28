package ai.mcbi.estimates;

import ai.mcbi.pieces.NearbyChunks;

// What an estimate needs of a chunk and the 8 around it, apart from the world, so any thread can
// read
// it.
public record ChunkCopy(ChunkContents contents, NearbyChunks nearby) {}
