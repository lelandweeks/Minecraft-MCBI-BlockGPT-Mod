package ai.mcbi.answers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ai.mcbi.journal.ChunkPosition;
import ai.mcbi.journal.Place;
import java.util.List;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

class ExploredDirectionsTest {
  private static final Place PLAYER = new Place("minecraft:overworld", 100, 64, -200);

  @Test
  void theFirstDirectionClockwiseIsNamedWhenSharesAreEqual() {
    // East of the player in full, and nothing in any other direction.
    assertEquals(
        List.of(
            line("mcbi.answers.directions.least", Direction.NORTH, 0),
            line("mcbi.answers.directions.most", Direction.EAST, 100)),
        describe(chunk -> {
          final int xGap = ChunkCenter.block(chunk.x()) - PLAYER.x();
          final int zGap = ChunkCenter.block(chunk.z()) - PLAYER.z();
          return (xGap != 0 || zGap != 0) && Direction.of(xGap, zGap) == Direction.EAST;
        }));
  }

  @Test
  void ninetyPercentEverywhereIsMostOfTheLand() {
    // One chunk in 20 is missing, then one in 8.
    assertEquals(
        List.of(
            new ChatText.Translated(
                "mcbi.answers.directions.mostly_seen", new ChatText.Plain("1,024"))),
        describe(chunk -> Math.floorMod(chunk.x() + chunk.z(), 20) != 0));
    assertEquals(2, describe(chunk -> Math.floorMod(chunk.x() + chunk.z(), 8) != 0).size());
  }

  @Test
  void aDimensionWithNothingRecordedHasNoDirections() {
    assertEquals(
        List.of(new ChatText.Translated("mcbi.answers.directions.none")), describe(chunk -> false));
  }

  private static List<ChatText> describe(Predicate<ChunkPosition> isRecorded) {
    return ExploredDirections.describe(isRecorded, PLAYER);
  }

  private static ChatText line(String key, Direction direction, int percent) {
    return new ChatText.Translated(
        key, new ChatText.Translated(direction.langKey()), new ChatText.Plain(percent));
  }
}
