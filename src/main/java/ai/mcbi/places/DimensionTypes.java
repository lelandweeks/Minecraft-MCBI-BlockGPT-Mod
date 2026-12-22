package ai.mcbi.places;

import java.util.Optional;
import java.util.Set;

// The dimension types known while the player is in playerDimension. The game tells the client the
// type of that dimension only.
public record DimensionTypes(String playerDimension, String playerDimensionType) {
  // The game's own dimensions. Each has a type with the same id.
  private static final Set<String> GAME_DIMENSIONS =
      Set.of("minecraft:overworld", "minecraft:the_nether", "minecraft:the_end");

  // Empty for another dimension, whose id may be the world's name and must not be sent.
  public Optional<String> typeOf(String dimension) {
    if (dimension.equals(playerDimension)) {
      return Optional.of(playerDimensionType);
    }
    return GAME_DIMENSIONS.contains(dimension) ? Optional.of(dimension) : Optional.empty();
  }
}
