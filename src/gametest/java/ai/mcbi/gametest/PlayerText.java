package ai.mcbi.gametest;

import java.util.Arrays;
import java.util.regex.Pattern;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

// Text as the player reads it.
final class PlayerText {
  // In no text of the mod or the game.
  private static final String VALUE_MARK = "\u0001";

  private PlayerText() {}

  // The text of a lang file key with its values filled in. The game shows a missing key as the key
  // itself, which a test would then find on the screen too.
  static String of(String key, Object... values) {
    if (!Language.getInstance().has(key)) {
      throw new AssertionError("No text for " + key);
    }
    return Component.translatable(key, values).getString();
  }

  // Matches the text of a key whose values the test cannot know, each a pattern of its own.
  static Pattern matching(String key, String... valuePatterns) {
    final Object[] marks = new Object[valuePatterns.length];
    for (int i = 0; i < marks.length; i++) {
      marks[i] = VALUE_MARK + i + VALUE_MARK;
    }
    String pattern = Pattern.quote(of(key, marks));
    for (int i = 0; i < marks.length; i++) {
      // Ends the quoted text before the value and starts it again after.
      pattern = pattern.replace((String) marks[i], "\\E" + valuePatterns[i] + "\\Q");
    }
    return Pattern.compile(pattern);
  }

  static Pattern exactly(String key, Object... values) {
    return Pattern.compile(Pattern.quote(of(key, values)));
  }

  // The texts of several keys, as the narrator reads them one after another.
  static Pattern together(String... keys) {
    final Component[] texts =
        Arrays.stream(keys).map(key -> Component.literal(of(key))).toArray(Component[]::new);
    return Pattern.compile(Pattern.quote(CommonComponents.joinForNarration(texts).getString()));
  }

  // A structure's position as /locate writes it.
  static String position(int x, int z) {
    return of("mcbi.answers.position", x, "~", z);
  }

  static String position(int x, int y, int z) {
    return of("mcbi.answers.position", x, y, z);
  }
}
