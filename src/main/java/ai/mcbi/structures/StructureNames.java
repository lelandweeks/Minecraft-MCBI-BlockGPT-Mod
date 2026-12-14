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
  private final Map<String, StructureKind> kindsById;
  private final Map<String, StructureKind> groupsByKey;

  private StructureNames(
      Map<FoundStructure, StructureLine> lines,
      Map<String, StructureKind> kindsById,
      Map<String, StructureKind> groupsByKey) {
    this.lines = Map.copyOf(lines);
    this.kindsById = Map.copyOf(kindsById);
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

  // An End City's kind whether or not it has a ship, since the journal records only its id.
  public StructureKind kindOf(String id) {
    final StructureKind known = kindsById.get(id);
    return known != null ? known : new StructureKind(id, IdNames.toTitleWords(id));
  }

  public Optional<StructureKind> groupByKey(String key) {
    return Optional.ofNullable(groupsByKey.get(key));
  }

  record Mapping(List<Group> groups) {}

  // ship is set only on End City and End Ship, which share the id end_city.
  record Group(String key, String name, String item, List<String> ids, boolean ship) {}

  private static StructureNames fromMapping(Mapping mapping) {
    final Map<FoundStructure, StructureLine> lines = new HashMap<>();
    final Map<String, StructureKind> kindsById = new HashMap<>();
    final Map<String, StructureKind> groupsByKey = new HashMap<>();
    for (Group group : mapping.groups()) {
      final var line = new StructureLine(group.name(), Optional.of(group.item()));
      final var kind = new StructureKind(group.key(), group.name());
      groupsByKey.put(group.key(), kind);
      for (String id : group.ids()) {
        lines.put(new FoundStructure(NAMESPACE + id, group.ship()), line);
        if (!group.ship()) {
          kindsById.put(NAMESPACE + id, kind);
        }
      }
    }
    return new StructureNames(lines, kindsById, groupsByKey);
  }
}
