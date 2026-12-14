package ai.mcbi.journal;

import java.time.Instant;
import java.util.List;

// places are the places of the container record whose block was seen to be gone.
public record ContainerGone(Instant time, List<Place> places) implements JournalEvent {
  public ContainerGone {
    places = List.copyOf(places);
  }
}
