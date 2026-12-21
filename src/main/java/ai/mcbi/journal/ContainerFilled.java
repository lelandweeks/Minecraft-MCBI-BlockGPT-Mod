package ai.mcbi.journal;

import java.time.Instant;
import java.util.List;

// The player put an item into the container. places holds one block, or both halves of a double
// chest.
public record ContainerFilled(Instant time, List<Place> places) implements JournalEvent {
  public ContainerFilled {
    places = List.copyOf(places);
  }
}
