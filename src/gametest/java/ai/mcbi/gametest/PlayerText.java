package ai.mcbi.gametest;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

// Text as the player reads it.
final class PlayerText {
  private PlayerText() {}

  // The text of a lang file key with its values filled in. The game shows a missing key as the key
  // itself, which a test would then find on the screen too.
  static String of(String key, Object... values) {
    if (!Language.getInstance().has(key)) {
      throw new AssertionError("No text for " + key);
    }
    return Component.translatable(key, values).getString();
  }

  // A structure's position as /locate writes it.
  static String position(int x, int z) {
    return of("mcbi.answers.position", x, "~", z);
  }

  static String position(int x, int y, int z) {
    return of("mcbi.answers.position", x, y, z);
  }
}
