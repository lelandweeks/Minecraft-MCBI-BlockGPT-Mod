package ai.mcbi.pieces;

import java.util.List;

// A part of a structure with a fixed shape. key is the structure's group key in structures.json.
// blocks has the most telling first. Sizes are in blocks.
public record Piece(
    String key, String name, int sizeX, int sizeY, int sizeZ, List<PieceBlock> blocks) {
  public Piece {
    blocks = List.copyOf(blocks);
  }
}
