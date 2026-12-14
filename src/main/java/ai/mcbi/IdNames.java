package ai.mcbi;

import java.util.Arrays;
import java.util.stream.Collectors;

public final class IdNames {
  private IdNames() {}

  // minecraft:village_plains and othermod:village/plains both become Village Plains.
  public static String toTitleWords(String id) {
    final String path = id.substring(id.indexOf(':') + 1);
    return Arrays.stream(path.split("[_/]"))
        .filter(word -> !word.isEmpty())
        .map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1))
        .collect(Collectors.joining(" "));
  }
}
