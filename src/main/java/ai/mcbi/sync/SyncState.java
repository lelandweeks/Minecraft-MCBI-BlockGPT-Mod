package ai.mcbi.sync;

import java.util.Optional;

// One world's sync.json. cursor is where the next download starts, empty before the first.
// isDeleted is whether the world was deleted from mcbi.ai, after which nothing about it is sent.
public record SyncState(
    SyncScope scope, SyncProgress progress, Optional<String> cursor, boolean isDeleted) {
  public static SyncState start(SyncScope scope) {
    return new SyncState(scope, SyncProgress.NONE, Optional.empty(), false);
  }

  public static SyncState deleted(SyncScope scope) {
    return new SyncState(scope, SyncProgress.NONE, Optional.empty(), true);
  }

  // Nothing is known yet about what the site holds from this computer.
  public boolean isNew() {
    return progress.equals(SyncProgress.NONE) && cursor.isEmpty();
  }

  public SyncState withProgress(SyncProgress changed) {
    return new SyncState(scope, changed, cursor, isDeleted);
  }

  public SyncState withCursor(String changed) {
    return new SyncState(scope, progress, Optional.of(changed), isDeleted);
  }
}
