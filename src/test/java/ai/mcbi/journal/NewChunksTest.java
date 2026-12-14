package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class NewChunksTest {
  private static final ChunkPosition OVERWORLD_ORIGIN =
      new ChunkPosition("minecraft:overworld", 0, 0);
  private static final ChunkPosition NETHER_ORIGIN =
      new ChunkPosition("minecraft:the_nether", 0, 0);
  private static final ChunkPosition OVERWORLD_EAST =
      new ChunkPosition("minecraft:overworld", 1, 0);

  @Test
  void aChunkThatLoadsAgainIsNotNew() {
    final var chunks = new NewChunks();
    chunks.markLoaded(OVERWORLD_ORIGIN);

    assertFalse(chunks.markLoaded(OVERWORLD_ORIGIN));
  }

  @Test
  void theSamePositionInAnotherDimensionIsNew() {
    final var chunks = new NewChunks();
    chunks.markLoaded(OVERWORLD_ORIGIN);

    assertTrue(chunks.markLoaded(NETHER_ORIGIN));
  }

  @Test
  void leavingTheWorldForgetsLoadedChunks() {
    final var chunks = new NewChunks();
    chunks.markLoaded(OVERWORLD_ORIGIN);
    chunks.awaitStructures(OVERWORLD_ORIGIN);

    chunks.clear();

    assertTrue(chunks.markLoaded(OVERWORLD_ORIGIN));
    assertEquals(List.of(), chunks.takeAwaitingStructures(1));
  }

  @Test
  void structureLookupsAreTakenInLoadOrderUpToTheLimit() {
    final var chunks = new NewChunks();
    chunks.awaitStructures(OVERWORLD_ORIGIN);
    chunks.awaitStructures(NETHER_ORIGIN);
    chunks.awaitStructures(OVERWORLD_EAST);

    assertEquals(List.of(OVERWORLD_ORIGIN, NETHER_ORIGIN), chunks.takeAwaitingStructures(2));
    assertEquals(List.of(OVERWORLD_EAST), chunks.takeAwaitingStructures(2));
  }
}
