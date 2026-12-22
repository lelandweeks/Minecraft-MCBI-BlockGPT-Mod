package ai.mcbi.journal;

import ai.mcbi.structures.StructureNames;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.Identifier;

// The structures the player's own /locate commands asked for and the game has not answered yet. The
// answer does not name its dimension, and /execute in can run /locate in another one, so only an
// answer to one of these is in the player's dimension.
public final class LocateRequests {
  private static final Set<String> LOCATE_COMMANDS = Set.of("locate", "minecraft:locate");
  private static final String STRUCTURE = "structure";

  private final List<Request> waiting = new ArrayList<>();

  // command has no slash, and dimension is the player's. Any command but /locate structure ends the
  // wait for earlier answers.
  public void commandSent(String command, String dimension) {
    final Optional<String> asked = structureAskedFor(command);
    if (asked.isEmpty()) {
      waiting.clear();
      return;
    }
    waiting.add(new Request(asked.get(), dimension));
  }

  // True once for each request. False when the player has changed dimension since they asked.
  public boolean takeAnswer(LocatedStructure answer) {
    return waiting.remove(new Request(answer.id(), answer.dimension()));
  }

  public void searchFailed(String idOrTag) {
    waiting.removeIf(request -> request.idOrTag().equals(idOrTag));
  }

  public void clear() {
    waiting.clear();
  }

  private static Optional<String> structureAskedFor(String command) {
    final String[] words = command.trim().split(" +");
    if (words.length != 3 || !LOCATE_COMMANDS.contains(words[0]) || !STRUCTURE.equals(words[1])) {
      return Optional.empty();
    }
    // The player may leave out minecraft:, which the game's answer never does.
    if (StructureNames.isTag(words[2])) {
      return Optional.ofNullable(Identifier.tryParse(StructureNames.tagId(words[2])))
          .map(id -> "#" + id);
    }
    return Optional.ofNullable(Identifier.tryParse(words[2])).map(Identifier::toString);
  }

  private record Request(String idOrTag, String dimension) {}
}
