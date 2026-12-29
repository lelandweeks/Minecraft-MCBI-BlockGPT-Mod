package ai.mcbi.answers;

import ai.mcbi.journal.ChunkPosition;
import ai.mcbi.journal.Place;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

// How much of the land around the player world history holds, in each direction.
public final class ExploredDirections {
  // Chosen: the four regions around the player, a few minutes' travel in each direction.
  private static final int RADIUS = 1024;
  private static final ChatText RADIUS_TEXT = ChatText.grouped(RADIUS);

  // Chosen: the rest is mostly gaps between the paths the player took.
  private static final double MOSTLY_SEEN = 0.9;

  private ExploredDirections() {}

  public static List<ChatText> describe(Predicate<ChunkPosition> isRecorded, Place player) {
    final List<ExploredShare> shares = measure(isRecorded, player);
    if (shares.stream().allMatch(share -> share.seen() == 0)) {
      return List.of(new ChatText.Translated("mcbi.answers.directions.none"));
    }
    if (shares.stream().allMatch(share -> share.share() >= MOSTLY_SEEN)) {
      return List.of(new ChatText.Translated("mcbi.answers.directions.mostly_seen", RADIUS_TEXT));
    }
    // min keeps the first of equal shares and max the last, so both ask for min.
    final ExploredShare least =
        shares.stream().min(Comparator.comparingDouble(ExploredShare::share)).orElseThrow();
    final ExploredShare most =
        shares.stream()
            .min(Comparator.comparingDouble(ExploredShare::share).reversed())
            .orElseThrow();
    return List.of(
        describe("mcbi.answers.directions.least", least),
        describe("mcbi.answers.directions.most", most));
  }

  // One share for each direction, clockwise from north. A chunk belongs to the direction its center
  // is in, and one centered on the player's own block to none.
  static List<ExploredShare> measure(Predicate<ChunkPosition> isRecorded, Place player) {
    final Map<Direction, int[]> seenAndTotal = new EnumMap<>(Direction.class);
    for (Direction direction : Direction.values()) {
      seenAndTotal.put(direction, new int[2]);
    }
    final int firstX = ChunkCenter.chunkOf(player.x() - RADIUS);
    final int lastX = ChunkCenter.chunkOf(player.x() + RADIUS);
    final int firstZ = ChunkCenter.chunkOf(player.z() - RADIUS);
    final int lastZ = ChunkCenter.chunkOf(player.z() + RADIUS);
    for (int x = firstX; x <= lastX; x++) {
      for (int z = firstZ; z <= lastZ; z++) {
        final int xGap = ChunkCenter.block(x) - player.x();
        final int zGap = ChunkCenter.block(z) - player.z();
        final int distanceSquared = xGap * xGap + zGap * zGap;
        if (distanceSquared == 0 || distanceSquared > RADIUS * RADIUS) {
          continue;
        }
        final int[] counts = seenAndTotal.get(Direction.of(xGap, zGap));
        counts[0] += isRecorded.test(new ChunkPosition(player.dimension(), x, z)) ? 1 : 0;
        counts[1]++;
      }
    }
    final List<ExploredShare> shares = new ArrayList<>();
    seenAndTotal.forEach(
        (direction, counts) -> shares.add(new ExploredShare(direction, counts[0], counts[1])));
    return shares;
  }

  private static ChatText describe(String key, ExploredShare share) {
    return new ChatText.Translated(
        key,
        new ChatText.Translated(share.direction().langKey()),
        new ChatText.Plain(share.percent()));
  }
}
