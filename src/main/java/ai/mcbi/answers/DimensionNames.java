package ai.mcbi.answers;

import java.util.Map;

public final class DimensionNames {
  private static final Map<String, String> KEYS =
      Map.of(
          "minecraft:overworld", "mcbi.dimension.overworld",
          "minecraft:the_nether", "mcbi.dimension.the_nether",
          "minecraft:the_end", "mcbi.dimension.the_end");

  private DimensionNames() {}

  // A dimension another mod adds is shown by its id.
  public static ChatText name(String dimension) {
    final String key = KEYS.get(dimension);
    return key != null ? new ChatText.Translated(key) : new ChatText.Plain(dimension);
  }
}
