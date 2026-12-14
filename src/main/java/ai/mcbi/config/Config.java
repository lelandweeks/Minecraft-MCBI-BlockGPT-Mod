package ai.mcbi.config;

public record Config(
    boolean isJournalEnabled, Corner structureStackCorner, boolean isStructureStackShown) {
  public static final Config DEFAULT = new Config(true, Corner.LOWER_LEFT, true);

  public Config withJournalEnabled(boolean isEnabled) {
    return new Config(isEnabled, structureStackCorner, isStructureStackShown);
  }

  public Config withStructureStackCorner(Corner corner) {
    return new Config(isJournalEnabled, corner, isStructureStackShown);
  }

  public Config withStructureStackShown(boolean isShown) {
    return new Config(isJournalEnabled, structureStackCorner, isShown);
  }
}
