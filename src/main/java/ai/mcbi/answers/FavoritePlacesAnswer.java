package ai.mcbi.answers;

import ai.mcbi.journal.Place;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

public final class FavoritePlacesAnswer {
  private FavoritePlacesAnswer() {}

  public static List<ChatText> describePlaces(List<FavoritePlace> places, Place player) {
    if (places.isEmpty()) {
      return List.of(
          new ChatText.Translated(
              "mcbi.answers.favorite_places.none",
              new ChatText.Plain(FavoritePlaces.COUNTING_TIME.toMinutes())));
    }
    final List<ChatText> lines = new ArrayList<>();
    lines.add(new ChatText.Translated("mcbi.answers.favorite_places.header"));
    for (int i = 0; i < places.size(); i++) {
      lines.add(describePlace(i + 1, places.get(i), player));
    }
    return lines;
  }

  private static ChatText describePlace(int rank, FavoritePlace place, Place player) {
    final List<ChatText> args =
        new ArrayList<>(
            List.of(
                new ChatText.Plain(rank),
                new ChatText.Plain(place.x()),
                new ChatText.Plain(place.z()),
                DimensionNames.name(place.dimension()),
                describeTimeSpent(Duration.ofSeconds(place.seconds())),
                describeContainers(place.containerCount())));
    if (!place.dimension().equals(player.dimension())) {
      return new ChatText.Translated("mcbi.answers.favorite_places.place_elsewhere", args);
    }
    args.add(
        GroundDistance.describeBlocks(
            GroundDistance.measureBetween(player.x(), player.z(), place.x(), place.z())));
    return new ChatText.Translated("mcbi.answers.favorite_places.place", args);
  }

  private static ChatText describeTimeSpent(Duration spent) {
    final ChatText minutes =
        ChatText.counted(spent.toMinutesPart(), "mcbi.duration.minute", "mcbi.duration.minutes");
    if (spent.toHours() < 1) {
      return minutes;
    }
    final ChatText hours =
        ChatText.counted(spent.toHours(), "mcbi.duration.hour", "mcbi.duration.hours");
    if (spent.toMinutesPart() == 0) {
      return hours;
    }
    return new ChatText.Translated("mcbi.duration.hours_and_minutes", hours, minutes);
  }

  private static ChatText describeContainers(int count) {
    if (count == 1) {
      return new ChatText.Translated("mcbi.answers.favorite_places.container");
    }
    return new ChatText.Translated(
        "mcbi.answers.favorite_places.containers", new ChatText.Plain(count));
  }
}
