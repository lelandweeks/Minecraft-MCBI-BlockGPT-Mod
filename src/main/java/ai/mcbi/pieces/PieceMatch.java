package ai.mcbi.pieces;

// A piece found in the world. right of the compared blocks were the piece's own. x, y and z are the
// lowest corner of its box.
public record PieceMatch(
    String key, String name, int x, int y, int z, int right, int compared, int kindsRight) {
  public double share() {
    return (double) right / compared;
  }
}
