package ai.mcbi.journal;

import java.time.Instant;
import java.util.List;

// places holds one block, or both halves of a double chest.
public record ContainerContents(
    Instant time, List<Place> places, String blockId, List<StoredItem> items)
    implements JournalEvent {
  public ContainerContents {
    places = List.copyOf(places);
    items = List.copyOf(items);
  }
}
