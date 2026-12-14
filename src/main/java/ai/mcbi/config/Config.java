package ai.mcbi.config;

public record Config(
    boolean isJournalEnabled, Corner structureStackCorner, boolean isStructureStackShown) {
  public static final Config DEFAULT = new Config(true, Corner.LOWER_LEFT, true);
}
