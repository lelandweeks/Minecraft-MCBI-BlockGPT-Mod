package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class JournalTest {
  private static final Optional<String> CHEST = Optional.of("minecraft:chest");
  private static final Place LEFT_HALF = new Place("minecraft:overworld", 1, 64, 2);
  private static final Place RIGHT_HALF = new Place("minecraft:overworld", 2, 64, 2);

  @Test
  void reopeningAContainerReplacesItsRecord() {
    final var journal = new Journal();
    journal.putContainer(contents(List.of(LEFT_HALF), "minecraft:stone"));

    journal.putContainer(contents(List.of(LEFT_HALF), "minecraft:dirt"));

    assertEquals(List.of(contents(List.of(LEFT_HALF), "minecraft:dirt")), journal.containers());
  }

  @Test
  void joiningAChestReplacesTheSingleChestRecord() {
    final var journal = new Journal();
    journal.putContainer(contents(List.of(LEFT_HALF), "minecraft:stone"));

    journal.putContainer(contents(List.of(LEFT_HALF, RIGHT_HALF), "minecraft:dirt"));

    assertEquals(
        List.of(contents(List.of(LEFT_HALF, RIGHT_HALF), "minecraft:dirt")), journal.containers());
  }

  @Test
  void containersAtDifferentPlacesAreKeptApart() {
    final var journal = new Journal();
    final var otherDimension = new Place("minecraft:the_nether", 1, 64, 2);
    journal.putContainer(contents(List.of(LEFT_HALF), "minecraft:stone"));

    journal.putContainer(contents(List.of(otherDimension), "minecraft:stone"));

    assertEquals(2, journal.containers().size());
  }

  @Test
  void containersWithoutPlacesAreKeptUnlessRepeated() {
    final var journal = new Journal();
    final var stone =
        new ContainerContents(List.of(), Optional.empty(), List.of(item("minecraft:stone")));
    final var dirt =
        new ContainerContents(List.of(), Optional.empty(), List.of(item("minecraft:dirt")));
    journal.putContainer(stone);
    journal.putContainer(dirt);

    journal.putContainer(stone);

    assertEquals(List.of(stone, dirt), journal.containers());
  }

  @Test
  void reopeningTheEnderChestReplacesItsRecord() {
    final var journal = new Journal();
    journal.putEnderChest(List.of(item("minecraft:stone")));

    journal.putEnderChest(List.of());

    assertEquals(Optional.of(List.of()), journal.enderChest());
  }

  private static ContainerContents contents(List<Place> places, String itemId) {
    return new ContainerContents(places, CHEST, List.of(item(itemId)));
  }

  private static StoredItem item(String id) {
    return new StoredItem(id, 1, List.of(), List.of(), 0, Optional.empty(), List.of());
  }
}
