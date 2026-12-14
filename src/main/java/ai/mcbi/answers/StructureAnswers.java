package ai.mcbi.answers;

import ai.mcbi.journal.BlockBox;
import ai.mcbi.journal.Place;
import ai.mcbi.journal.StructureSighting;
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

  // The journal records an End City's id but not whether it has a ship.
  private static final String END_SHIP = "end-ship";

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
      lines.add(kindLine(kind, player));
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
    if (END_SHIP.equals(group.key())) {
      return new ChatText.Translated("mcbi.answers.nearest.end_ship");
    }
    final ChatText name = new ChatText.Plain(group.name());
    final List<StructureSighting> ofGroup =
        structures.stream()
            .filter(structure -> names.kindOf(structure.id()).key().equals(group.key()))
            .toList();
    final List<StructureSighting> here =
        ofGroup.stream()
            .filter(structure -> structure.dimension().equals(player.dimension()))
            .toList();
    if (!here.isEmpty()) {
      return nearestLine(name, closest(here, player), player);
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

  // distance is along the ground, so it is 0 above or below the box as well as inside it.
  private record Sighted(StructureSighting structure, double distance, boolean isInside) {}

  private record KindFound(StructureKind kind, int count, Sighted nearest) {}

  // Nearest kind first.
  private static List<KindFound> kindsIn(
      List<StructureSighting> structures, StructureNames names, Place player) {
    final Map<StructureKind, List<StructureSighting>> byKind = new LinkedHashMap<>();
    for (StructureSighting structure : structures) {
      if (structure.dimension().equals(player.dimension())) {
        byKind
            .computeIfAbsent(names.kindOf(structure.id()), kind -> new ArrayList<>())
            .add(structure);
      }
    }
    final List<KindFound> kinds = new ArrayList<>();
    for (Map.Entry<StructureKind, List<StructureSighting>> entry : byKind.entrySet()) {
      kinds.add(
          new KindFound(
              entry.getKey(), entry.getValue().size(), closest(entry.getValue(), player)));
    }
    kinds.sort(
        Comparator.comparingDouble((KindFound kind) -> kind.nearest().distance())
            .thenComparing(kind -> kind.kind().name()));
    return kinds;
  }

  private static Set<String> dimensionsOfKindsOnlyElsewhere(
      List<StructureSighting> structures, StructureNames names, Place player) {
    final Set<String> kindsHere = new TreeSet<>();
    for (StructureSighting structure : structures) {
      if (structure.dimension().equals(player.dimension())) {
        kindsHere.add(names.kindOf(structure.id()).key());
      }
    }
    final Set<String> dimensions = new TreeSet<>();
    for (StructureSighting structure : structures) {
      if (!kindsHere.contains(names.kindOf(structure.id()).key())) {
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
                GroundDistance.measureToBox(structure.box(), player.x(), player.z()),
                isInside(structure.box(), player)))
        .min(
            Comparator.comparingDouble(Sighted::distance)
                .thenComparing(sighted -> !sighted.isInside()))
        .orElseThrow();
  }

  private static boolean isInside(BlockBox box, Place player) {
    return player.x() >= box.minX()
        && player.x() <= box.maxX()
        && player.y() >= box.minY()
        && player.y() <= box.maxY()
        && player.z() >= box.minZ()
        && player.z() <= box.maxZ();
  }

  private static ChatText kindLine(KindFound kind, Place player) {
    final ChatText name = new ChatText.Plain(kind.kind().name());
    final ChatText count = new ChatText.Plain(kind.count());
    final BlockBox box = kind.nearest().structure().box();
    final ChatText x = new ChatText.Plain(centerX(box));
    final ChatText z = new ChatText.Plain(centerZ(box));
    if (kind.nearest().isInside()) {
      return new ChatText.Translated("mcbi.answers.structures.kind_inside", name, count, x, z);
    }
    if (kind.nearest().distance() == 0) {
      final String key =
          isBelow(box, player)
              ? "mcbi.answers.structures.kind_below"
              : "mcbi.answers.structures.kind_above";
      return new ChatText.Translated(key, name, count, x, z);
    }
    return new ChatText.Translated(
        "mcbi.answers.structures.kind",
        name,
        count,
        x,
        z,
        GroundDistance.describeBlocks(kind.nearest().distance()));
  }

  private static ChatText nearestLine(ChatText name, Sighted nearest, Place player) {
    final BlockBox box = nearest.structure().box();
    final ChatText x = new ChatText.Plain(centerX(box));
    final ChatText z = new ChatText.Plain(centerZ(box));
    if (nearest.isInside()) {
      return new ChatText.Translated("mcbi.answers.nearest.inside", name, x, z);
    }
    if (nearest.distance() == 0) {
      final String key =
          isBelow(box, player) ? "mcbi.answers.nearest.below" : "mcbi.answers.nearest.above";
      return new ChatText.Translated(key, name, x, z);
    }
    return new ChatText.Translated(
        "mcbi.answers.nearest.found",
        name,
        x,
        z,
        GroundDistance.describeBlocks(nearest.distance()));
  }

  private static boolean isBelow(BlockBox box, Place player) {
    return box.maxY() < player.y();
  }

  private static ChatText moreLine(int more) {
    return more == 1
        ? new ChatText.Translated("mcbi.answers.structures.one_more")
        : new ChatText.Translated("mcbi.answers.structures.more", new ChatText.Plain(more));
  }

  private static ChatText dimensionList(Set<String> dimensions) {
    return new ChatText.Joined(dimensions.stream().map(DimensionNames::name).toList());
  }

  private static int centerX(BlockBox box) {
    return Math.floorDiv(box.minX() + box.maxX(), 2);
  }

  private static int centerZ(BlockBox box) {
    return Math.floorDiv(box.minZ() + box.maxZ(), 2);
  }
}
