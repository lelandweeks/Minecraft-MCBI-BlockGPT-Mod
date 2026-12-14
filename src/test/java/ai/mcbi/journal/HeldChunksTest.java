package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class HeldChunksTest {
  private static final String END = "minecraft:the_end";

  // The End City Leland stood in, with the journal turned on at render distance 16.
  @Test
  void everyChunkTheClientHoldsAroundThePlayerIsWalkedNearestFirst() {
    final var player = new ChunkPosition(END, 62, -16);

    final List<ChunkPosition> chunks = HeldChunks.around(player, 16);

    assertEquals(39 * 39, chunks.size());
    assertEquals(player, chunks.getFirst());
    assertTrue(chunks.contains(new ChunkPosition(END, 63, -18)));
    assertTrue(chunks.contains(new ChunkPosition(END, 62 + 19, -16 - 19)));
    assertFalse(chunks.contains(new ChunkPosition(END, 62 + 20, -16)));
    assertTrue(chunks.stream().allMatch(chunk -> chunk.dimension().equals(END)));
  }

  @Test
  void aViewDistanceUnderTwoHoldsAsManyAsTwo() {
    final var player = new ChunkPosition(END, 0, 0);

    assertEquals(HeldChunks.around(player, 2), HeldChunks.around(player, 0));
  }
}
