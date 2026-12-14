package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class ContainerPlacesTest {
  private static final Place WEST_HALF = new Place("minecraft:overworld", 10, 64, -3);
  private static final Place EAST_HALF = new Place("minecraft:overworld", 11, 64, -3);

  @Test
  void doubleChestGivesBothHalves() {
    assertEquals(List.of(WEST_HALF, EAST_HALF), ContainerPlaces.doubleChest(WEST_HALF, 1, 0));
  }

  @Test
  void eitherHalfGivesTheSamePlaces() {
    assertEquals(
        ContainerPlaces.doubleChest(WEST_HALF, 1, 0),
        ContainerPlaces.doubleChest(EAST_HALF, -1, 0));
  }

  @Test
  void halvesJoinedAlongZKeepTheirHeightAndDimension() {
    final var north = new Place("minecraft:the_nether", 4, 30, 7);

    assertEquals(
        List.of(north, new Place("minecraft:the_nether", 4, 30, 8)),
        ContainerPlaces.doubleChest(north, 0, 1));
  }
}
