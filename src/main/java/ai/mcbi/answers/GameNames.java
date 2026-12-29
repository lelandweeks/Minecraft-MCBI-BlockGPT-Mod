package ai.mcbi.answers;

import ai.mcbi.IdNames;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

// The game's own names, in the player's language. Each key is built the way the game builds it. An
// id without a name in the lang files is shown in title words.
public final class GameNames {
  private GameNames() {}

  public static ChatText biome(String id) {
    return named("biome.", id);
  }

  public static ChatText enchantment(String id) {
    return named("enchantment.", id);
  }

  // I for 1.
  public static ChatText enchantmentLevel(int level) {
    return new ChatText.GameName("enchantment.level." + level, Integer.toString(level));
  }

  public static ChatText entity(String id) {
    return named("entity.", id);
  }

  public static ChatText profession(String id) {
    final String key = "entity." + id.replace(":", ".villager.");
    return new ChatText.GameName(key, IdNames.toTitleWords(id));
  }

  // A block's item is keyed as the block, which only the item knows.
  public static ChatText item(String id) {
    final String words = IdNames.toTitleWords(id);
    return BuiltInRegistries.ITEM
        .getOptional(Identifier.parse(id))
        .<ChatText>map(item -> new ChatText.GameName(item.getDescriptionId(), words))
        .orElseGet(() -> new ChatText.Plain(words));
  }

  private static ChatText named(String prefix, String id) {
    final String key = prefix + id.replace(':', '.').replace('/', '.');
    return new ChatText.GameName(key, IdNames.toTitleWords(id));
  }
}
