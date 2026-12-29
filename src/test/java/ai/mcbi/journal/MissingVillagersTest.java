package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MissingVillagersTest {
  private final MissingVillagers missing = new MissingVillagers();

  @Test
  void aVillagerIsGoneAfterFiveSecondsWithoutABreak() {
    assertEquals(List.of(), takeAt(0, Set.of("villager-1")));
    assertEquals(List.of(), takeAt(4, Set.of("villager-1")));
    assertEquals(List.of(), takeAt(5, Set.of()));
    assertEquals(List.of(), takeAt(6, Set.of("villager-1")));
    assertEquals(List.of(), takeAt(10, Set.of("villager-1", "villager-2")));
    assertEquals(List.of("villager-1"), takeAt(11, Set.of("villager-1", "villager-2")));
    assertEquals(List.of("villager-2"), takeAt(15, Set.of("villager-2")));
  }

  @Test
  void aWaitDoesNotGoOnInTheNextWorld() {
    takeAt(0, Set.of("villager-1"));
    missing.clear();

    assertEquals(List.of(), takeAt(6, Set.of("villager-1")));
  }

  private List<String> takeAt(int seconds, Set<String> villagerIds) {
    return missing.take(villagerIds, Duration.ofSeconds(seconds).toNanos());
  }
}
