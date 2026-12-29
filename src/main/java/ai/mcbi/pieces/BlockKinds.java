package ai.mcbi.pieces;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Numbers the blocks pieces are made of. Blocks the game swaps for each other at random share one.
public final class BlockKinds {
  // A block in no piece, or air.
  public static final int OTHER = 0;

  // A block that says nothing: a server may fake it, or it is not loaded.
  public static final int UNKNOWN = -1;

  // Servers fake air too. Counting it for nothing would let a few blocks in an empty place match.
  private static final Set<String> AIRS =
      Set.of("minecraft:air", "minecraft:cave_air", "minecraft:void_air");

  private static final String RESOURCE = "/assets/mcbi/piece-blocks.json";

  private final Set<String> hidden;
  private final Set<String> ground;
  private final Set<String> common;
  private final Map<String, String> swaps = new HashMap<>();
  private final Map<String, Integer> numbers = new HashMap<>();

  private BlockKinds(BlocksFile file) {
    this.hidden = Set.copyOf(file.hidden());
    this.ground = Set.copyOf(file.ground());
    this.common = Set.copyOf(file.common());
    for (List<String> swapped : file.swapped()) {
      swapped.forEach(id -> swaps.put(id, swapped.getFirst()));
    }
  }

  public static BlockKinds load() {
    try (InputStream stream = BlockKinds.class.getResourceAsStream(RESOURCE);
        Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
      return new BlockKinds(new Gson().fromJson(reader, BlocksFile.class));
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not read " + RESOURCE, exception);
    }
  }

  // Whether the block can tell a piece from the land around it.
  public boolean isTelling(String id) {
    return !hidden.contains(id) && !ground.contains(id);
  }

  // Whether there is so much of it that a search from each one takes too long.
  boolean isCommon(String id) {
    return common.contains(kindOf(id));
  }

  // Gives the block a number when it has none. For the blocks of pieces.
  int add(String id) {
    return numbers.computeIfAbsent(kindOf(id), kind -> numbers.size() + 1);
  }

  // For the blocks of the world.
  public int numberOf(String id) {
    if (AIRS.contains(id)) {
      return OTHER;
    }
    return hidden.contains(id) ? UNKNOWN : numbers.getOrDefault(kindOf(id), OTHER);
  }

  public String kindOf(String id) {
    return swaps.getOrDefault(id, id);
  }

  private record BlocksFile(
      List<String> hidden, List<String> ground, List<List<String>> swapped, List<String> common) {}
}
