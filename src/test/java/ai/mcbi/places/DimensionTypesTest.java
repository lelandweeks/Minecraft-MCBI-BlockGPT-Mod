package ai.mcbi.places;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ai.mcbi.answers.FavoritePlace;
import ai.mcbi.journal.ChunkPosition;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DimensionTypesTest {
  private static final DimensionTypes TYPES =
      new DimensionTypes("minecraft:steves_world", "minecraft:overworld");

  @Test
  void aDimensionIdIsNeverGivenAsATypeUnlessItIsTheGamesOwn() {
    assertEquals(Optional.of("minecraft:overworld"), TYPES.typeOf("minecraft:steves_world"));
    assertEquals(Optional.of("minecraft:the_nether"), TYPES.typeOf("minecraft:the_nether"));
    assertEquals(Optional.empty(), TYPES.typeOf("minecraft:alexs_world"));
  }

  @Test
  void aPlaceIsKeptByItsDimensionsType() {
    final var chunk = new ChunkPosition("minecraft:steves_world", 2, -3);
    final var place = new FavoritePlace(chunk, 40, -40, 900, 0, Set.of(chunk));

    assertEquals(Optional.of(new PlaceKey("minecraft:overworld", 2, -3)), TYPES.keyOf(place));
  }
}
