package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class JournalTest {
  private static final Place CHEST = new Place("minecraft:overworld", 1, 64, 2);

  @Test
  void reopeningAContainerReplacesItsRecord() {
    final var journal = new Journal();
    journal.putContainer(
        new ContainerContents(CHEST, "minecraft:chest", List.of(item("minecraft:stone"))));

    journal.putContainer(
        new ContainerContents(CHEST, "minecraft:chest", List.of(item("minecraft:dirt"))));

    assertEquals(
        List.of(new ContainerContents(CHEST, "minecraft:chest", List.of(item("minecraft:dirt")))),
        journal.containers());
  }

  @Test
  void containersAtDifferentPlacesAreKeptApart() {
    final var journal = new Journal();
    final var otherDimension = new Place("minecraft:the_nether", 1, 64, 2);
    journal.putContainer(new ContainerContents(CHEST, "minecraft:chest", List.of()));

    journal.putContainer(new ContainerContents(otherDimension, "minecraft:chest", List.of()));

    assertEquals(2, journal.containers().size());
  }

  @Test
  void reopeningTheEnderChestReplacesItsRecord() {
    final var journal = new Journal();
    journal.putEnderChest(List.of(item("minecraft:stone")));

    journal.putEnderChest(List.of());

    assertEquals(Optional.of(List.of()), journal.enderChest());
  }

  private static StoredItem item(String id) {
    return new StoredItem(id, 1, List.of(), List.of(), 0, Optional.empty(), List.of());
  }
}
