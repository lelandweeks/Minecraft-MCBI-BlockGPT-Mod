package ai.mcbi.journal;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

// The player placed a container's block. A double chest is two blocks, each placed on its own.
// otherHalf is the chest this one joined.
public record ContainerPlaced(Instant time, Place place, Optional<Place> otherHalf, String blockId)
    implements JournalEvent {
  public List<Place> places() {
    return Stream.concat(Stream.of(place), otherHalf.stream()).toList();
  }

  ContainerPlaced withoutOtherHalf() {
    return new ContainerPlaced(time, place, Optional.empty(), blockId);
  }

  // The container before the player first opens it: only its kind is known.
  ContainerContents unopened() {
    return new ContainerContents(time, places(), blockId, List.of());
  }
}
