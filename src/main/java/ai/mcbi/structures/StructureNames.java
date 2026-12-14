package ai.mcbi.structures;

import ai.mcbi.IdNames;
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
import java.util.Optional;

public final class StructureNames {
  private static final String RESOURCE = "/assets/mcbi/structures.json";
  private static final String NAMESPACE = "minecraft:";

  private final Map<FoundStructure, StructureLine> lines;
  private final Map<FoundStructure, StructureKind> kinds;
  private final Map<String, StructureKind> groupsByKey;

  private StructureNames(
      Map<FoundStructure, StructureLine> lines,
      Map<FoundStructure, StructureKind> kinds,
      Map<String, StructureKind> groupsByKey) {
    this.lines = Map.copyOf(lines);
    this.kinds = Map.copyOf(kinds);
    this.groupsByKey = Map.copyOf(groupsByKey);
  }

  public static StructureNames load() {
    try (InputStream stream = StructureNames.class.getResourceAsStream(RESOURCE);
        Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
      return fromMapping(new Gson().fromJson(reader, Mapping.class));
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not read " + RESOURCE, exception);
    }
  }

  public StructureLine lineFor(FoundStructure structure) {
    final StructureLine known = lines.get(structure);
    return known != null
        ? known
        : new StructureLine(IdNames.toTitleWords(structure.id()), Optional.empty());
  }

  public StructureKind kindOf(FoundStructure structure) {
    final StructureKind known = kinds.get(structure);
    return known != null
        ? known
        : new StructureKind(structure.id(), IdNames.toTitleWords(structure.id()));
  }

  public Optional<StructureKind> groupByKey(String key) {
    return Optional.ofNullable(groupsByKey.get(key));
  }

  record Mapping(List<Group> groups) {}

  // ship is set only on End City and End City with Ship, which share the id end_city.
  record Group(String key, String name, String item, List<String> ids, boolean ship) {}

  private static StructureNames fromMapping(Mapping mapping) {
    final Map<FoundStructure, StructureLine> lines = new HashMap<>();
    final Map<FoundStructure, StructureKind> kinds = new HashMap<>();
    final Map<String, StructureKind> groupsByKey = new HashMap<>();
    for (Group group : mapping.groups()) {
      final var line = new StructureLine(group.name(), Optional.of(group.item()));
      final var kind = new StructureKind(group.key(), group.name());
      groupsByKey.put(group.key(), kind);
      for (String id : group.ids()) {
        final var structure = new FoundStructure(NAMESPACE + id, group.ship());
        lines.put(structure, line);
        kinds.put(structure, kind);
      }
    }
    return new StructureNames(lines, kinds, groupsByKey);
  }
}
