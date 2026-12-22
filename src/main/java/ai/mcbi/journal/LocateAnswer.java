package ai.mcbi.journal;

import ai.mcbi.structures.StructureNames;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;

// Reads the game's answer to /locate structure from the message's own parts, never from its text.
public final class LocateAnswer {
  private static final String SUCCESS_KEY = "commands.locate.structure.success";
  private static final String BRACKETS_KEY = "chat.square_brackets";
  private static final String COORDINATES_KEY = "chat.coordinates";
  // The game shows this for y, since a structure is located by x and z only.
  private static final String NO_HEIGHT = "~";
  private static final String NOT_FOUND_KEY = "commands.locate.structure.not_found";

  private LocateAnswer() {}

  // Empty for every other message.
  public static Optional<LocatedStructure> read(Component message, String dimension, Instant time) {
    // The name, the coordinates and the distance.
    final List<Object> answer = arguments(message, SUCCESS_KEY);
    if (answer.size() != 3
        || !(answer.get(0) instanceof String name)
        || !(answer.get(2) instanceof Integer)) {
      return Optional.empty();
    }
    final List<Object> brackets = arguments(answer.get(1), BRACKETS_KEY);
    if (brackets.size() != 1) {
      return Optional.empty();
    }
    // x, y and z.
    final List<Object> coordinates = arguments(brackets.getFirst(), COORDINATES_KEY);
    if (coordinates.size() != 3
        || !(coordinates.get(0) instanceof Integer x)
        || !NO_HEIGHT.equals(coordinates.get(1))
        || !(coordinates.get(2) instanceof Integer z)) {
      return Optional.empty();
    }
    return idOrTag(name)
        .map(id -> new LocatedStructure(time, id, dimension, x, z, LocateSource.LOCATE));
  }

  // The id or tag /locate structure did not find. Empty for every other message. The game puts a
  // command's failure inside an empty message.
  public static Optional<String> readNotFound(Component message) {
    return message.getSiblings().stream()
        .flatMap(part -> arguments(part, NOT_FOUND_KEY).stream())
        .filter(argument -> argument instanceof String)
        .map(argument -> (String) argument)
        .findFirst();
  }

  // Empty when part is not a translation of key.
  private static List<Object> arguments(Object part, String key) {
    if (part instanceof Component component
        && component.getContents() instanceof TranslatableContents translation
        && translation.getKey().equals(key)) {
      return List.of(translation.getArgs());
    }
    return List.of();
  }

  // The game names a structure by its id. It names a tag as the tag, a space, and the id of the
  // structure found in brackets: "#minecraft:village (minecraft:village_plains)".
  private static Optional<String> idOrTag(String name) {
    final String[] words = name.split(" ", -1);
    if (words.length == 1 && isId(name)) {
      return Optional.of(name);
    }
    if (words.length == 2 && isTag(words[0]) && isBracketedId(words[1])) {
      return Optional.of(words[0]);
    }
    return Optional.empty();
  }

  private static boolean isTag(String word) {
    return StructureNames.isTag(word) && isId(StructureNames.tagId(word));
  }

  private static boolean isBracketedId(String word) {
    return word.startsWith("(") && word.endsWith(")") && isId(word.substring(1, word.length() - 1));
  }

  // The game always writes the namespace, which tryParse would otherwise fill in.
  private static boolean isId(String word) {
    final Identifier id = Identifier.tryParse(word);
    return id != null && id.toString().equals(word);
  }
}
