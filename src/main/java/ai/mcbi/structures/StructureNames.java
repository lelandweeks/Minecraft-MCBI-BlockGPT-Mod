package ai.mcbi.structures;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Names and icons for structures, from mcbi.ai's seed map as copied into structures.json. */
public final class StructureNames {
  private static final String RESOURCE = "/assets/mcbi/structures.json";
  private static final String NAMESPACE = "minecraft:";

  private final Map<FoundStructure, StructureLine> lines;

  private StructureNames(Map<FoundStructure, StructureLine> lines) {
    this.lines = Map.copyOf(lines);
  }

  /** Reads the mapping the mod ships with. */
  public static StructureNames load() {
    try (InputStream stream = StructureNames.class.getResourceAsStream(RESOURCE);
        Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
      return fromMapping(new Gson().fromJson(reader, Mapping.class));
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not read " + RESOURCE, exception);
    }
  }

  /** The seed map's group for a structure, or a name made from an id the seed map does not know. */
  public StructureLine lineFor(FoundStructure structure) {
    final StructureLine known = lines.get(structure);
    return known != null ? known : new StructureLine(nameFromId(structure.id()), Optional.empty());
  }

  record Mapping(List<Group> groups) {}

  /** {@code ship} is set only on End City and End Ship, which share the id end_city. */
  record Group(String name, String item, List<String> ids, boolean ship) {}

  private static StructureNames fromMapping(Mapping mapping) {
    final Map<FoundStructure, StructureLine> lines = new HashMap<>();
    for (Group group : mapping.groups()) {
      final var line = new StructureLine(group.name(), Optional.of(group.item()));
      for (String id : group.ids()) {
        lines.put(new FoundStructure(NAMESPACE + id, group.ship()), line);
      }
    }
    return new StructureNames(lines);
  }

  /** {@code minecraft:sky_tower} reads "Sky Tower"; the namespace is left out. */
  private static String nameFromId(String id) {
    final String path = id.substring(id.indexOf(':') + 1);
    return Arrays.stream(path.split("[_/]"))
        .filter(word -> !word.isEmpty())
        .map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1))
        .collect(Collectors.joining(" "));
  }
}
