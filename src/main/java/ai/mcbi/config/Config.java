package ai.mcbi.config;

/** What config/mcbi.json holds: the corner the structure stack is drawn in. */
public record Config(Corner corner) {
  public static final Config DEFAULT = new Config(Corner.LOWER_LEFT);
}
