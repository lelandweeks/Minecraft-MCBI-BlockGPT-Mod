package ai.mcbi.answers;

// How many of the chunks in one direction world history holds. total is above 0.
public record ExploredShare(Direction direction, int seen, int total) {
  public double share() {
    return (double) seen / total;
  }

  // Rounded down, so 90 never shows for less than 90%.
  public int percent() {
    return seen * 100 / total;
  }
}
