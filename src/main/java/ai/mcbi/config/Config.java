package ai.mcbi.config;

/**
 * What config/mcbi.json holds: the corner the structure stack is drawn in, and whether it shows.
 */
public record Config(Corner corner, boolean isStructureStackShown) {
  public static final Config DEFAULT = new Config(Corner.LOWER_LEFT, true);
}
