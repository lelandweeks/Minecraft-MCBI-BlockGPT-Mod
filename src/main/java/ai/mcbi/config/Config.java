package ai.mcbi.config;

public record Config(boolean isJournalEnabled) {
  public static final Config DEFAULT = new Config(true);
}
