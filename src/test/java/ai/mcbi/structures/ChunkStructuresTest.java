package ai.mcbi.structures;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.structures.BuriedTreasurePieces;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ChunkStructuresTest {
  // The overworld's build height.
  private static final LevelHeightAccessor OVERWORLD = LevelHeightAccessor.create(-64, 384);

  @BeforeAll
  static void startGame() {
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
  }

  @Test
  void structureWithAPieceInTheChunkReachesIt() {
    assertTrue(ChunkStructures.reaches(List.of(piece(5, 5)), new ChunkPos(0, 0), OVERWORLD));
  }

  @Test
  void pieceOnTheChunkEdgeReachesOnlyThatChunk() {
    final List<StructurePiece> pieces = List.of(piece(15, 0));
    assertTrue(ChunkStructures.reaches(pieces, new ChunkPos(0, 0), OVERWORLD));
    assertFalse(ChunkStructures.reaches(pieces, new ChunkPos(1, 0), OVERWORLD));
  }

  @Test
  void chunkBetweenPiecesIsNotReachedThoughTheStructureBoxCoversIt() {
    final List<StructurePiece> pieces = List.of(piece(1, 1), piece(33, 1));
    assertTrue(ChunkStructures.reaches(pieces, new ChunkPos(0, 0), OVERWORLD));
    assertFalse(ChunkStructures.reaches(pieces, new ChunkPos(1, 0), OVERWORLD));
    assertTrue(ChunkStructures.reaches(pieces, new ChunkPos(2, 0), OVERWORLD));
  }

  // A one-block piece at block x, z.
  private static StructurePiece piece(int x, int z) {
    return new BuriedTreasurePieces.BuriedTreasurePiece(new BlockPos(x, 64, z));
  }
}
