package ai.mcbi.config;

public record Config(Corner corner, boolean isStructureStackShown) {
  public static final Config DEFAULT = new Config(Corner.LOWER_LEFT, true);
}
