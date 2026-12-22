package ai.mcbi.answers;

import ai.mcbi.journal.ChunkPosition;
import ai.mcbi.journal.Place;
import ai.mcbi.places.PlaceName;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class FavoritePlacesAnswer {
  private FavoritePlacesAnswer() {}

  // names holds the names BlockGPT suggested, by each place's busiest chunk.
  public static List<ChatText> describePlaces(
      List<FavoritePlace> places, Map<ChunkPosition, PlaceName> names, Place player) {
    if (places.isEmpty()) {
      return List.of(
          new ChatText.Translated(
              "mcbi.answers.favorite_places.none",
              new ChatText.Plain(FavoritePlaces.COUNTING_TIME.toMinutes())));
    }
    final List<ChatText> lines = new ArrayList<>();
    lines.add(new ChatText.Translated("mcbi.answers.favorite_places.header"));
    for (int i = 0; i < places.size(); i++) {
      final FavoritePlace place = places.get(i);
      lines.add(
          describePlace(
              i + 1, place, Optional.ofNullable(names.get(place.busiestChunk())), player));
    }
    return lines;
  }

  private static ChatText describePlace(
      int rank, FavoritePlace place, Optional<PlaceName> name, Place player) {
    final String key =
        name.isPresent()
            ? "mcbi.answers.favorite_places.named_place"
            : "mcbi.answers.favorite_places.place";
    final List<ChatText> args = new ArrayList<>();
    args.add(new ChatText.Plain(rank));
    if (name.isPresent()) {
      args.add(new ChatText.Plain(name.get().name()));
      args.add(new ChatText.Translated(name.get().kind().langKey()));
    }
    args.add(Position.describe(place.x(), place.z()));
    args.add(DimensionNames.name(place.dimension()));
    args.add(describeTimeSpent(Duration.ofSeconds(place.seconds())));
    args.add(describeContainers(place.containerCount()));
    if (!place.dimension().equals(player.dimension())) {
      return new ChatText.Translated(key + "_elsewhere", args);
    }
    args.add(
        GroundDistance.describeBlocks(
            GroundDistance.measureBetween(player.x(), player.z(), place.x(), place.z())));
    return new ChatText.Translated(key, args);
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
