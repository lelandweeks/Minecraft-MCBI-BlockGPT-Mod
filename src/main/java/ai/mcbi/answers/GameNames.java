package ai.mcbi.answers;

import ai.mcbi.IdNames;

// The game's own names, in the player's language. Each key is built the way the game builds it. An
// id without a name in the lang files is shown in title words.
public final class GameNames {
  private GameNames() {}

  public static ChatText biome(String id) {
    return named("biome.", id);
  }

  public static ChatText entity(String id) {
    return named("entity.", id);
  }

  private static ChatText named(String prefix, String id) {
    final String key = prefix + id.replace(':', '.').replace('/', '.');
    return new ChatText.GameName(key, IdNames.toTitleWords(id));
  }
}
