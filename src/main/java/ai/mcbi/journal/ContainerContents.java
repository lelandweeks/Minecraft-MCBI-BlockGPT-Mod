package ai.mcbi.journal;

import java.util.List;

public record ContainerContents(Place place, String blockId, List<StoredItem> items) {
  public ContainerContents {
    items = List.copyOf(items);
  }
}
