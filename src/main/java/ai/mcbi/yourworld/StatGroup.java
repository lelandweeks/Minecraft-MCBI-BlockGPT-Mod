package ai.mcbi.yourworld;

import java.util.List;

// One heading of the World history tab. Without lines, the group is not shown.
public record StatGroup(String headingKey, List<StatLine> lines) {
  public StatGroup {
    lines = List.copyOf(lines);
  }
}
