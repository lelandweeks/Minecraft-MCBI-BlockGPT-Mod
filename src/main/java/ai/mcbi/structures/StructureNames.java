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
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.resources.Identifier;

public final class StructureNames {
  private static final String RESOURCE = "/assets/mcbi/structures.json";
  private static final String NAMESPACE = "minecraft:";
  private static final String TAG_PREFIX = "#";

  private final Map<FoundStructure, StructureLine> lines;
  private final Map<FoundStructure, StructureKind> kinds;
  private final Map<String, StructureKind> groupsByKey;
  private final Map<String, StructureLine> linesByKey;

  private StructureNames(
      Map<FoundStructure, StructureLine> lines,
      Map<FoundStructure, StructureKind> kinds,
      Map<String, StructureKind> groupsByKey,
      Map<String, StructureLine> linesByKey) {
    this.lines = Map.copyOf(lines);
    this.kinds = Map.copyOf(kinds);
    this.groupsByKey = Map.copyOf(groupsByKey);
    this.linesByKey = Map.copyOf(linesByKey);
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

  // key is one of a group in structures.json.
  public StructureLine lineOfGroup(String key) {
    return linesByKey.get(key);
  }

  public StructureKind kindOf(FoundStructure structure) {
    final StructureKind known = kinds.get(structure);
    return known != null
        ? known
        : new StructureKind(structure.id(), IdNames.toTitleWords(structure.id()));
  }

  // idOrTag is what the game names when it locates a structure. A tag whose structures are all in
  // one group is of that kind; any other tag is a kind of its own, named by the tag.
  public StructureKind kindOfIdOrTag(String idOrTag) {
    if (!isTag(idOrTag)) {
      return kindOf(new FoundStructure(idOrTag, false));
    }
    final Set<StructureKind> groups =
        GameStructureTags.structuresIn(idOrTag).stream()
            .map(id -> kindOf(new FoundStructure(id, false)))
            .collect(Collectors.toSet());
    return groups.size() == 1 ? groups.iterator().next() : new StructureKind(idOrTag, idOrTag);
  }

  public static boolean isTag(String idOrTag) {
    return idOrTag.startsWith(TAG_PREFIX);
  }

  // The tag's id, without its #.
  public static String tagId(String tag) {
    return tag.substring(TAG_PREFIX.length());
  }

  // Whether the structure named by idOrTag can be the one with this id. The structures a data pack
  // adds to a tag, or puts in a tag of its own, are not known here, so those always can.
  public static boolean canBe(String idOrTag, String id) {
    if (!isTag(idOrTag)) {
      return idOrTag.equals(id);
    }
    final Set<String> known = GameStructureTags.structuresIn(idOrTag);
    return known.isEmpty()
        || known.contains(id)
        || !Identifier.parse(id).getNamespace().equals(Identifier.DEFAULT_NAMESPACE);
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
    final Map<String, StructureLine> linesByKey = new HashMap<>();
    for (Group group : mapping.groups()) {
      final var line = new StructureLine(group.name(), Optional.of(group.item()));
      final var kind = new StructureKind(group.key(), group.name());
      groupsByKey.put(group.key(), kind);
      linesByKey.put(group.key(), line);
      for (String id : group.ids()) {
        final var structure = new FoundStructure(NAMESPACE + id, group.ship());
        lines.put(structure, line);
        kinds.put(structure, kind);
      }
    }
    return new StructureNames(lines, kinds, groupsByKey, linesByKey);
  }
}
