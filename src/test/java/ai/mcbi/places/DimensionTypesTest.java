package ai.mcbi.places;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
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
}
