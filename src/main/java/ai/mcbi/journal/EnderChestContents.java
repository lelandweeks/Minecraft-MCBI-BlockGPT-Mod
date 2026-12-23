package ai.mcbi.journal;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

// gameItems is empty in a record from another computer, which holds only what was sent. sentItems
// is empty in a record version 0.2.0 wrote, which was never sent.
public record EnderChestContents(
    Instant time, Optional<List<StoredItem>> gameItems, Optional<List<SentItem>> sentItems)
    implements JournalEvent {
  public EnderChestContents {
    gameItems = gameItems.map(List::copyOf);
    sentItems = sentItems.map(List::copyOf);
  }

  public static EnderChestContents recorded(Instant time, List<StoredItem> items) {
    return new EnderChestContents(time, Optional.of(items), Optional.of(SentItems.from(items)));
  }

  public static EnderChestContents received(Instant time, List<SentItem> items) {
    return new EnderChestContents(time, Optional.empty(), Optional.of(items));
  }

  // The newest record replaces any other, whichever computer it is from. One with the items the
  // record already has replaces it only on a later day, so the record's date is always the day the
  // chest was last opened. A record that was never sent is replaced by itself with its sent items.
  boolean replaces(EnderChestContents recorded) {
    if (time.equals(recorded.time)) {
      return recorded.sentItems.isEmpty();
    }
    final boolean isRepeat =
        gameItems.isPresent()
            && gameItems.equals(recorded.gameItems)
            && !day().isAfter(recorded.day());
    return time.isAfter(recorded.time) && !isRepeat;
  }

  // In UTC, as the time is written.
  private LocalDate day() {
    return LocalDate.ofInstant(time, ZoneOffset.UTC);
  }
}
