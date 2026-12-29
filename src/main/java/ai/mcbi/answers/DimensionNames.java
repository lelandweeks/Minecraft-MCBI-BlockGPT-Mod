package ai.mcbi.answers;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

public final class DimensionNames {
  private static final Map<String, String> KEYS =
      Map.of(
          "minecraft:overworld", "mcbi.dimension.overworld",
          "minecraft:the_nether", "mcbi.dimension.the_nether",
          "minecraft:the_end", "mcbi.dimension.the_end");

  // The Overworld, the Nether, the End, then the others by id.
  public static final Comparator<String> ORDER =
      Comparator.comparingInt(DimensionNames::rank).thenComparing(Comparator.naturalOrder());

  private static final List<String> GAME_ORDER =
      List.of("minecraft:overworld", "minecraft:the_nether", "minecraft:the_end");

  private DimensionNames() {}

  // As a heading or a label, "Nether" rather than "the Nether".
  public static ChatText label(String dimension) {
    return GAME_ORDER.contains(dimension)
        ? new ChatText.Translated(
            "mcbi.dimension.label." + dimension.substring("minecraft:".length()))
        : new ChatText.Plain(dimension);
  }

  private static int rank(String dimension) {
    final int rank = GAME_ORDER.indexOf(dimension);
    return rank < 0 ? GAME_ORDER.size() : rank;
  }

  // A dimension another mod adds is shown by its id.
  public static ChatText name(String dimension) {
    final String key = KEYS.get(dimension);
    return key != null ? new ChatText.Translated(key) : new ChatText.Plain(dimension);
  }
}
