package ai.mcbi.sync;

public enum SyncStatus {
  // No world is open, or the mod keeps no journal of it.
  NO_WORLD,
  // mcbi.ai does not hold everything this computer recorded yet.
  WAITING,
  SYNCED,
  DELETED
}
