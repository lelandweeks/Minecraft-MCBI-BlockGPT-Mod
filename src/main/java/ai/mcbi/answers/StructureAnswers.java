package ai.mcbi.answers;

import ai.mcbi.journal.BlockBox;
import ai.mcbi.journal.Place;
import ai.mcbi.journal.StructureSighting;
import ai.mcbi.structures.FoundStructure;
import ai.mcbi.structures.StructureKind;
import ai.mcbi.structures.StructureNames;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

public final class StructureAnswers {
  // Chosen: ten kinds, the heading and the closing lines fit in the open chat's 20 lines.
  private static final int MAX_KINDS = 10;

  // Set by the game.
  private static final int CHUNK_SIZE = 16;

  // The locate_offset of a structure's set, which /locate adds to the start chunk's corner. In the
  // game's 26.4 data only buried_treasures has one; the journal does not record a data pack's.
  private static final Map<String, LocateOffset> LOCATE_OFFSETS =
      Map.of("minecraft:buried_treasure", new LocateOffset(9, 9));
  private static final LocateOffset NO_OFFSET = new LocateOffset(0, 0);

  // A structure the player is in comes first, then the nearest.
  private static final Comparator<Sighted> NEAREST_FIRST =
      Comparator.comparing((Sighted sighted) -> sighted.where() != Where.INSIDE)
          .thenComparingLong(Sighted::distance);

  private StructureAnswers() {}

  public static List<ChatText> listKinds(
      List<StructureSighting> structures, StructureNames names, Place player) {
    if (structures.isEmpty()) {
      return List.of(new ChatText.Translated("mcbi.answers.structures.none"));
    }
    final ChatText dimension = DimensionNames.name(player.dimension());
    final List<KindFound> kinds = kindsIn(structures, names, player);
    final Set<String> otherDimensions = dimensionsOfKindsOnlyElsewhere(structures, names, player);
    if (kinds.isEmpty()) {
      return List.of(
          new ChatText.Translated(
              "mcbi.answers.structures.none_here", dimension, dimensionList(otherDimensions)));
    }
    final List<ChatText> lines = new ArrayList<>();
    lines.add(new ChatText.Translated("mcbi.answers.structures.header", dimension));
    for (KindFound kind : kinds.subList(0, Math.min(MAX_KINDS, kinds.size()))) {
      lines.add(kindLine(kind));
    }
    if (kinds.size() > MAX_KINDS) {
      lines.add(moreLine(kinds.size() - MAX_KINDS));
    }
    if (!otherDimensions.isEmpty()) {
      lines.add(
          new ChatText.Translated(
              "mcbi.answers.structures.other_dimensions", dimensionList(otherDimensions)));
    }
    return lines;
  }

  public static ChatText findNearest(
      List<StructureSighting> structures, StructureKind group, StructureNames names, Place player) {
    final ChatText name = new ChatText.Plain(group.name());
    final List<StructureSighting> ofGroup =
        structures.stream()
            .filter(structure -> kindOf(structure, names).key().equals(group.key()))
            .toList();
    final List<StructureSighting> here =
        ofGroup.stream()
            .filter(structure -> structure.dimension().equals(player.dimension()))
            .toList();
    if (!here.isEmpty()) {
      return nearestLine(name, closest(here, player));
    }
    if (!ofGroup.isEmpty()) {
      final Set<String> dimensions =
          ofGroup.stream()
              .map(StructureSighting::dimension)
              .collect(Collectors.toCollection(TreeSet::new));
      return new ChatText.Translated(
          "mcbi.answers.nearest.other_dimension",
          name,
          DimensionNames.name(player.dimension()),
          dimensionList(dimensions));
    }
    return new ChatText.Translated("mcbi.answers.nearest.none", name);
  }

  // Where the player is against the structure's box; the box is used for nothing else.
  private enum Where {
    INSIDE,
    ABOVE,
    BELOW,
    AWAY
  }

  // distance is to the structure's position, measured as /locate measures it.
  private record Sighted(StructureSighting structure, long distance, Where where) {}

  private record KindFound(StructureKind kind, int count, Sighted nearest) {}

  // Nearest kind first.
  private static List<KindFound> kindsIn(
      List<StructureSighting> structures, StructureNames names, Place player) {
    final Map<StructureKind, List<StructureSighting>> byKind = new LinkedHashMap<>();
    for (StructureSighting structure : structures) {
      if (structure.dimension().equals(player.dimension())) {
        byKind.computeIfAbsent(kindOf(structure, names), kind -> new ArrayList<>()).add(structure);
      }
    }
    final List<KindFound> kinds = new ArrayList<>();
    for (Map.Entry<StructureKind, List<StructureSighting>> entry : byKind.entrySet()) {
      kinds.add(
          new KindFound(
              entry.getKey(), entry.getValue().size(), closest(entry.getValue(), player)));
    }
    kinds.sort(
        Comparator.comparing(KindFound::nearest, NEAREST_FIRST)
            .thenComparing(kind -> kind.kind().name()));
    return kinds;
  }

  private static Set<String> dimensionsOfKindsOnlyElsewhere(
      List<StructureSighting> structures, StructureNames names, Place player) {
    final Set<String> kindsHere = new TreeSet<>();
    for (StructureSighting structure : structures) {
      if (structure.dimension().equals(player.dimension())) {
        kindsHere.add(kindOf(structure, names).key());
      }
    }
    final Set<String> dimensions = new TreeSet<>();
    for (StructureSighting structure : structures) {
      if (!kindsHere.contains(kindOf(structure, names).key())) {
        dimensions.add(structure.dimension());
      }
    }
    return dimensions;
  }

  // structures is not empty.
  private static Sighted closest(List<StructureSighting> structures, Place player) {
    return structures.stream()
        .map(structure ->
            new Sighted(
                structure,
                GroundDistance.measureLikeLocate(
                    player.x(), player.z(), locateX(structure), locateZ(structure)),
                where(structure.box(), player)))
        .min(NEAREST_FIRST)
        .orElseThrow();
  }

  // ABOVE and BELOW say where the structure is from the player.
  private static Where where(BlockBox box, Place player) {
    final boolean isOverFootprint =
        player.x() >= box.minX()
            && player.x() <= box.maxX()
            && player.z() >= box.minZ()
            && player.z() <= box.maxZ();
    if (!isOverFootprint) {
      return Where.AWAY;
    }
    if (player.y() > box.maxY()) {
      return Where.BELOW;
    }
    return player.y() < box.minY() ? Where.ABOVE : Where.INSIDE;
  }

  private static ChatText kindLine(KindFound kind) {
    final Sighted nearest = kind.nearest();
    final ChatText name = new ChatText.Plain(kind.kind().name());
    final ChatText count = new ChatText.Plain(kind.count());
    final ChatText x = new ChatText.Plain(locateX(nearest.structure()));
    final ChatText z = new ChatText.Plain(locateZ(nearest.structure()));
    return switch (nearest.where()) {
      case INSIDE ->
          new ChatText.Translated("mcbi.answers.structures.kind_inside", name, count, x, z);
      case ABOVE ->
          new ChatText.Translated("mcbi.answers.structures.kind_above", name, count, x, z);
      case BELOW ->
          new ChatText.Translated("mcbi.answers.structures.kind_below", name, count, x, z);
      case AWAY ->
          new ChatText.Translated(
              "mcbi.answers.structures.kind",
              name,
              count,
              x,
              z,
              GroundDistance.describeBlocks(nearest.distance()));
    };
  }

  private static ChatText nearestLine(ChatText name, Sighted nearest) {
    final ChatText x = new ChatText.Plain(locateX(nearest.structure()));
    final ChatText z = new ChatText.Plain(locateZ(nearest.structure()));
    return switch (nearest.where()) {
      case INSIDE -> new ChatText.Translated("mcbi.answers.nearest.inside", name, x, z);
      case ABOVE -> new ChatText.Translated("mcbi.answers.nearest.above", name, x, z);
      case BELOW -> new ChatText.Translated("mcbi.answers.nearest.below", name, x, z);
      case AWAY ->
          new ChatText.Translated(
              "mcbi.answers.nearest.found",
              name,
              x,
              z,
              GroundDistance.describeBlocks(nearest.distance()));
    };
  }

  private static ChatText moreLine(int more) {
    return more == 1
        ? new ChatText.Translated("mcbi.answers.structures.one_more")
        : new ChatText.Translated("mcbi.answers.structures.more", new ChatText.Plain(more));
  }

  private static ChatText dimensionList(Set<String> dimensions) {
    return new ChatText.Joined(dimensions.stream().map(DimensionNames::name).toList());
  }

  // An End City without ship information yet is counted as an End City.
  private static StructureKind kindOf(StructureSighting structure, StructureNames names) {
    return names.kindOf(new FoundStructure(structure.id(), structure.hasShip().orElse(false)));
  }

  // /locate shows the lowest x and z corner of the chunk a structure starts in, plus its offset.
  private static int locateX(StructureSighting structure) {
    return structure.startChunkX() * CHUNK_SIZE
        + LOCATE_OFFSETS.getOrDefault(structure.id(), NO_OFFSET).x();
  }

  private static int locateZ(StructureSighting structure) {
    return structure.startChunkZ() * CHUNK_SIZE
        + LOCATE_OFFSETS.getOrDefault(structure.id(), NO_OFFSET).z();
  }

  private record LocateOffset(int x, int z) {}
}
