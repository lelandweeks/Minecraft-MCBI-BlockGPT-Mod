package ai.mcbi.measurement;

import java.util.Set;

// A Nether Fortress from its fences alone. No rule set has this, since players can place them.
record FenceGuesser() implements Guesser {
  private static final String FENCE = "minecraft:nether_brick_fence";
  private static final Set<String> FORTRESS = Set.of("nether-fortress");

  @Override
  public String name() {
    return "fences alone";
  }

  @Override
  public Set<String> kinds() {
    return FORTRESS;
  }

  @Override
  public Set<String> guess(ChunkSample chunk) {
    final boolean isGuessed =
        chunk.contents().dimension().equals("minecraft:the_nether")
            && chunk.contents().blocks().containsKey(FENCE);
    return isGuessed ? FORTRESS : Set.of();
  }

  @Override
  public Set<String> seen(String kind, ChunkSample chunk) {
    return Set.of(FENCE);
  }
}
