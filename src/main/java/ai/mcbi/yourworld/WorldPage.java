package ai.mcbi.yourworld;

import ai.mcbi.answers.ChatText;
import java.util.List;

// What the World history tab shows.
public record WorldPage(
    ChatText about,
    StatGroup explored,
    StatGroup time,
    StatGroup storage,
    StatGroup found,
    StatGroup deaths,
    StatGroup places) {
  public List<StatGroup> leftColumn() {
    return shown(explored, time, storage);
  }

  public List<StatGroup> rightColumn() {
    return shown(found, deaths, places);
  }

  public List<StatGroup> oneColumn() {
    return shown(explored, time, found, deaths, storage, places);
  }

  private static List<StatGroup> shown(StatGroup... groups) {
    return List.of(groups).stream().filter(group -> !group.lines().isEmpty()).toList();
  }
}
