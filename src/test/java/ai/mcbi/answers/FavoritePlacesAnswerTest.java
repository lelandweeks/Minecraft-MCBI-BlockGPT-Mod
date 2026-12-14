package ai.mcbi.answers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ai.mcbi.journal.Place;
import java.util.List;
import org.junit.jupiter.api.Test;

class FavoritePlacesAnswerTest {
  private static final Place PLAYER = new Place("minecraft:overworld", 0, 64, 0);

  @Test
  void noPlaceYetSaysHowOneAppears() {
    assertEquals(
        List.of(
            new ChatText.Translated("mcbi.answers.favorite_places.none", new ChatText.Plain(10))),
        FavoritePlacesAnswer.describePlaces(List.of(), PLAYER));
  }

  @Test
  void showsDistanceOnlyForPlacesInThePlayersDimension() {
    final List<FavoritePlace> places =
        List.of(
            new FavoritePlace("minecraft:overworld", 30, 40, 3900, 1),
            new FavoritePlace("minecraft:the_nether", 8, 8, 700, 0));

    assertEquals(
        List.of(
            new ChatText.Translated("mcbi.answers.favorite_places.header"),
            new ChatText.Translated(
                "mcbi.answers.favorite_places.place",
                new ChatText.Plain(1),
                new ChatText.Plain(30),
                new ChatText.Plain(40),
                new ChatText.Translated("mcbi.dimension.overworld"),
                new ChatText.Translated(
                    "mcbi.duration.hours_and_minutes",
                    new ChatText.Translated("mcbi.duration.hour"),
                    new ChatText.Translated("mcbi.duration.minutes", new ChatText.Plain(5))),
                new ChatText.Translated("mcbi.answers.favorite_places.container"),
                new ChatText.Translated("mcbi.answers.blocks", new ChatText.Plain(50))),
            new ChatText.Translated(
                "mcbi.answers.favorite_places.place_elsewhere",
                new ChatText.Plain(2),
                new ChatText.Plain(8),
                new ChatText.Plain(8),
                new ChatText.Translated("mcbi.dimension.the_nether"),
                new ChatText.Translated("mcbi.duration.minutes", new ChatText.Plain(11)),
                new ChatText.Translated(
                    "mcbi.answers.favorite_places.containers", new ChatText.Plain(0)))),
        FavoritePlacesAnswer.describePlaces(places, PLAYER));
  }
}
