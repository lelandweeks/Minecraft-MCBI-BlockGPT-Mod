package ai.mcbi.journal;

import java.util.List;
import java.util.Optional;

// places holds one block, both halves of a double chest, or none when the block is unknown; the
// block id is known exactly when places is not empty.
public record ContainerContents(
    List<Place> places, Optional<String> blockId, List<StoredItem> items) {
  public ContainerContents {
    places = List.copyOf(places);
    items = List.copyOf(items);
  }
}
