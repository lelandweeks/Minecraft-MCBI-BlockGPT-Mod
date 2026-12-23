package ai.mcbi.journal;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

public record EnderChestContents(Instant time, List<StoredItem> items) implements JournalEvent {
  public EnderChestContents {
    items = List.copyOf(items);
  }

  // What mcbi.ai is sent about the items.
  public List<SentItem> sentItems() {
    return SentItems.from(items);
  }

  // In UTC, as the time is written.
  LocalDate day() {
    return LocalDate.ofInstant(time, ZoneOffset.UTC);
  }
}
