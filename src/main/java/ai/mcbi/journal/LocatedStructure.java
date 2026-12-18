package ai.mcbi.journal;

import java.time.Instant;

// A structure the game named. id is a structure id or a tag with its #; x and z are the block
// position /locate shows for it.
public record LocatedStructure(
    Instant time, String id, String dimension, int x, int z, LocateSource source)
    implements JournalEvent {}
