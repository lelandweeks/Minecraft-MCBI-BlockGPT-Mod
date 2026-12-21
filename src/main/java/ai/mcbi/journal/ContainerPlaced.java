package ai.mcbi.journal;

import java.time.Instant;

// The player placed a container's block. A double chest is two blocks, each placed on its own.
public record ContainerPlaced(Instant time, Place place) implements JournalEvent {}
