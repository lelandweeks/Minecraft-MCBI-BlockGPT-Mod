package ai.mcbi.config;

public record Config(
    boolean isJournalEnabled,
    Corner structureStackCorner,
    boolean isStructureStackShown,
    boolean isWorldHistoryOn,
    boolean isDeathLineShown,
    boolean isStructureStackShownOnServers) {
  public static final Config DEFAULT =
      new Config(true, Corner.LOWER_LEFT, true, false, true, false);

  public Config withJournalEnabled(boolean isEnabled) {
    return new Config(
        isEnabled,
        structureStackCorner,
        isStructureStackShown,
        isWorldHistoryOn,
        isDeathLineShown,
        isStructureStackShownOnServers);
  }

  public Config withStructureStackCorner(Corner corner) {
    return new Config(
        isJournalEnabled,
        corner,
        isStructureStackShown,
        isWorldHistoryOn,
        isDeathLineShown,
        isStructureStackShownOnServers);
  }

  public Config withStructureStackShown(boolean isShown) {
    return new Config(
        isJournalEnabled,
        structureStackCorner,
        isShown,
        isWorldHistoryOn,
        isDeathLineShown,
        isStructureStackShownOnServers);
  }

  public Config withWorldHistoryOn(boolean isOn) {
    return new Config(
        isJournalEnabled,
        structureStackCorner,
        isStructureStackShown,
        isOn,
        isDeathLineShown,
        isStructureStackShownOnServers);
  }

  public Config withDeathLineShown(boolean isShown) {
    return new Config(
        isJournalEnabled,
        structureStackCorner,
        isStructureStackShown,
        isWorldHistoryOn,
        isShown,
        isStructureStackShownOnServers);
  }

  public Config withStructureStackShownOnServers(boolean isShown) {
    return new Config(
        isJournalEnabled,
        structureStackCorner,
        isStructureStackShown,
        isWorldHistoryOn,
        isDeathLineShown,
        isShown);
  }
}
