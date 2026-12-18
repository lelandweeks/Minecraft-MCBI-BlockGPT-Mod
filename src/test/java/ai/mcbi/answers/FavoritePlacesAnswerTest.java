package ai.mcbi.answers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ai.mcbi.journal.ChunkPosition;
import ai.mcbi.journal.Place;
import ai.mcbi.places.PlaceKind;
import ai.mcbi.places.PlaceName;
import ai.mcbi.places.SavedPlaceNames;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class FavoritePlacesAnswerTest {
  private static final Place PLAYER = new Place("minecraft:overworld", 0, 64, 0);

  @Test
  void noPlaceYetSaysHowOneAppears() {
    assertEquals(
        List.of(
            new ChatText.Translated("mcbi.answers.favorite_places.none", new ChatText.Plain(10))),
        FavoritePlacesAnswer.describePlaces(List.of(), SavedPlaceNames.NONE, PLAYER));
  }

  @Test
  void showsDistanceOnlyForPlacesInThePlayersDimension() {
    final List<FavoritePlace> places =
        List.of(
            place("minecraft:overworld", 30, 40, 3900, 1),
            place("minecraft:the_nether", 8, 8, 700, 0));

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
        FavoritePlacesAnswer.describePlaces(places, SavedPlaceNames.NONE, PLAYER));
  }

  @Test
  void aNamedPlaceStartsWithItsNameAndKind() {
    final FavoritePlace named = place("minecraft:overworld", 8, 8, 700, 0);
    final FavoritePlace unnamed = place("minecraft:overworld", 200, 8, 700, 0);
    final FavoritePlace namedElsewhere = place("minecraft:the_nether", 8, 8, 700, 0);
    final var names =
        new SavedPlaceNames(
            Optional.empty(),
            Map.of(
                named.busiestChunk(), new PlaceName("Main base", PlaceKind.BASE),
                namedElsewhere.busiestChunk(), new PlaceName("Portal", PlaceKind.PORTAL)));

    final List<ChatText> lines =
        FavoritePlacesAnswer.describePlaces(List.of(named, unnamed, namedElsewhere), names, PLAYER);

    final var first = (ChatText.Translated) lines.get(1);
    assertEquals("mcbi.answers.favorite_places.named_place", first.key());
    assertEquals(
        List.of(
            new ChatText.Plain(1),
            new ChatText.Plain("Main base"),
            new ChatText.Translated("mcbi.place_kind.base"),
            new ChatText.Plain(8)),
        first.args().subList(0, 4));
    assertEquals("mcbi.answers.favorite_places.place", ((ChatText.Translated) lines.get(2)).key());
    assertEquals(
        "mcbi.answers.favorite_places.named_place_elsewhere",
        ((ChatText.Translated) lines.get(3)).key());
  }

  @Test
  void aNameKeptForACustomDimensionShowsWhileThePlayerIsElsewhere() {
    final FavoritePlace custom = place("minecraft:steves_world", 8, 8, 700, 0);
    final var names =
        new SavedPlaceNames(
            Optional.empty(),
            Map.of(custom.busiestChunk(), new PlaceName("Main base", PlaceKind.BASE)));

    final var line =
        (ChatText.Translated)
            FavoritePlacesAnswer.describePlaces(List.of(custom), names, PLAYER).get(1);

    assertEquals("mcbi.answers.favorite_places.named_place_elsewhere", line.key());
    assertEquals(new ChatText.Plain("Main base"), line.args().get(1));
  }

  // One chunk, the one x and z lie in.
  private static FavoritePlace place(
      String dimension, int x, int z, long seconds, int containerCount) {
    final var chunk = new ChunkPosition(dimension, x >> 4, z >> 4);
    return new FavoritePlace(chunk, x, z, seconds, containerCount, Set.of(chunk));
  }
}
