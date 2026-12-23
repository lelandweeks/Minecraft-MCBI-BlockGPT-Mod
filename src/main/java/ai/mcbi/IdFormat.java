package ai.mcbi;

import java.util.regex.Pattern;

public final class IdFormat {
  // The game's namespace:path form, with the characters it allows in each part.
  private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

  private IdFormat() {}

  public static boolean isId(String text) {
    return ID.matcher(text).matches();
  }
}
