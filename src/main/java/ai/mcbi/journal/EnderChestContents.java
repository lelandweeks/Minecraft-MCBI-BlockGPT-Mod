package ai.mcbi.journal;

import java.time.Instant;
import java.util.List;

public record EnderChestContents(Instant time, List<StoredItem> items) implements JournalEvent {
  public EnderChestContents {
    items = List.copyOf(items);
  }
}
