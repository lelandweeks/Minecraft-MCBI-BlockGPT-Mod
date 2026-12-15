package ai.mcbi.config;

public record Config(
    boolean isJournalEnabled,
    Corner structureStackCorner,
    boolean isStructureStackShown,
    boolean isSharingWorldDetails) {
  public static final Config DEFAULT = new Config(true, Corner.LOWER_LEFT, true, false);

  public Config withJournalEnabled(boolean isEnabled) {
    return new Config(
        isEnabled, structureStackCorner, isStructureStackShown, isSharingWorldDetails);
  }

  public Config withStructureStackCorner(Corner corner) {
    return new Config(isJournalEnabled, corner, isStructureStackShown, isSharingWorldDetails);
  }

  public Config withStructureStackShown(boolean isShown) {
    return new Config(isJournalEnabled, structureStackCorner, isShown, isSharingWorldDetails);
  }

  public Config withSharingWorldDetails(boolean isSharing) {
    return new Config(isJournalEnabled, structureStackCorner, isStructureStackShown, isSharing);
  }
}
