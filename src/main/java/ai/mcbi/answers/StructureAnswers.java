package ai.mcbi.answers;

import ai.mcbi.journal.BlockBox;
import ai.mcbi.journal.LocateSource;
import ai.mcbi.journal.Place;
import ai.mcbi.structures.StructureKind;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

public final class StructureAnswers {
  // Chosen: ten kinds, the heading and the closing lines fit in the open chat's 20 lines.
  private static final int MAX_KINDS = 10;

  // The seed map's group key.
  private static final String END_CITY_WITH_SHIP = "end-ship";

  // A structure the player is in comes first, then the nearest.
  private static final Comparator<Sighted> NEAREST_FIRST =
      Comparator.comparing((Sighted sighted) -> sighted.where() != Where.INSIDE)
          .thenComparingLong(Sighted::distance);

  private StructureAnswers() {}

  public static List<ChatText> listKinds(
      List<ListedStructure> structures, WorldType world, Place player) {
    if (structures.isEmpty()) {
      return List.of(
          new ChatText.Translated(
              switch (world) {
                case SINGLE_PLAYER -> "mcbi.answers.structures.none";
                case SERVER -> "mcbi.answers.structures.none_on_server";
              }));
    }
    final ChatText dimension = DimensionNames.name(player.dimension());
    final List<KindFound> kinds = kindsIn(structures, player);
    final Set<String> otherDimensions = dimensionsOfKindsOnlyElsewhere(structures, player);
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
      List<ListedStructure> structures, StructureKind group, WorldType world, Place player) {
    final ChatText name = new ChatText.Plain(group.name());
    final List<ListedStructure> ofGroup =
        structures.stream()
            .filter(structure -> structure.kind().key().equals(group.key()))
            .toList();
    final List<ListedStructure> here =
        ofGroup.stream()
            .filter(structure -> structure.dimension().equals(player.dimension()))
            .toList();
    if (!here.isEmpty()) {
      return nearestLine(name, closest(here, player));
    }
    if (!ofGroup.isEmpty()) {
      final Set<String> dimensions =
          ofGroup.stream()
              .map(ListedStructure::dimension)
              .collect(Collectors.toCollection(TreeSet::new));
      return new ChatText.Translated(
          "mcbi.answers.nearest.other_dimension",
          name,
          DimensionNames.name(player.dimension()),
          dimensionList(dimensions));
    }
    return new ChatText.Translated(
        switch (world) {
          case SINGLE_PLAYER -> "mcbi.answers.nearest.none";
          case SERVER ->
              END_CITY_WITH_SHIP.equals(group.key())
                  ? "mcbi.answers.nearest.no_ship_on_server"
                  : "mcbi.answers.nearest.none_on_server";
        },
        name);
  }

  // Where the player is against the structure's box; the box is used for nothing else. A structure
  // without one is AWAY.
  private enum Where {
    INSIDE,
    ABOVE,
    BELOW,
    AWAY
  }

  // distance is to the structure's position, measured as /locate measures it.
  private record Sighted(ListedStructure structure, long distance, Where where) {}

  private record KindFound(StructureKind kind, int count, Sighted nearest) {}

  // Nearest kind first.
  private static List<KindFound> kindsIn(List<ListedStructure> structures, Place player) {
    final Map<StructureKind, List<ListedStructure>> byKind = new LinkedHashMap<>();
    for (ListedStructure structure : structures) {
      if (structure.dimension().equals(player.dimension())) {
        byKind.computeIfAbsent(structure.kind(), kind -> new ArrayList<>()).add(structure);
      }
    }
    final List<KindFound> kinds = new ArrayList<>();
    for (Map.Entry<StructureKind, List<ListedStructure>> entry : byKind.entrySet()) {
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
      List<ListedStructure> structures, Place player) {
    final Set<String> kindsHere = new TreeSet<>();
    for (ListedStructure structure : structures) {
      if (structure.dimension().equals(player.dimension())) {
        kindsHere.add(structure.kind().key());
      }
    }
    final Set<String> dimensions = new TreeSet<>();
    for (ListedStructure structure : structures) {
      if (!kindsHere.contains(structure.kind().key())) {
        dimensions.add(structure.dimension());
      }
    }
    return dimensions;
  }

  // structures is not empty.
  private static Sighted closest(List<ListedStructure> structures, Place player) {
    return structures.stream()
        .map(structure ->
            new Sighted(
                structure,
                GroundDistance.measureLikeLocate(
                    player.x(), player.z(), structure.x(), structure.z()),
                structure.box().map(box -> where(box, player)).orElse(Where.AWAY)))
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
    final ChatText x = new ChatText.Plain(nearest.structure().x());
    final ChatText z = new ChatText.Plain(nearest.structure().z());
    return switch (nearest.where()) {
      case INSIDE ->
          new ChatText.Translated("mcbi.answers.structures.kind_inside", name, count, x, z);
      case ABOVE ->
          new ChatText.Translated("mcbi.answers.structures.kind_above", name, count, x, z);
      case BELOW ->
          new ChatText.Translated("mcbi.answers.structures.kind_below", name, count, x, z);
      case AWAY ->
          new ChatText.Translated(
              kindKey(nearest.structure().source()),
              name,
              count,
              x,
              z,
              GroundDistance.describeBlocks(nearest.distance()));
    };
  }

  private static ChatText nearestLine(ChatText name, Sighted nearest) {
    final ChatText x = new ChatText.Plain(nearest.structure().x());
    final ChatText z = new ChatText.Plain(nearest.structure().z());
    return switch (nearest.where()) {
      case INSIDE -> new ChatText.Translated("mcbi.answers.nearest.inside", name, x, z);
      case ABOVE -> new ChatText.Translated("mcbi.answers.nearest.above", name, x, z);
      case BELOW -> new ChatText.Translated("mcbi.answers.nearest.below", name, x, z);
      case AWAY ->
          new ChatText.Translated(
              nearestKey(nearest.structure().source()),
              name,
              x,
              z,
              GroundDistance.describeBlocks(nearest.distance()));
    };
  }

  private static String kindKey(Optional<LocateSource> source) {
    if (source.isEmpty()) {
      return "mcbi.answers.structures.kind";
    }
    return switch (source.get()) {
      case LOCATE -> "mcbi.answers.structures.kind_from_locate";
      case MAP -> "mcbi.answers.structures.kind_from_map";
    };
  }

  private static String nearestKey(Optional<LocateSource> source) {
    if (source.isEmpty()) {
      return "mcbi.answers.nearest.found";
    }
    return switch (source.get()) {
      case LOCATE -> "mcbi.answers.nearest.found_from_locate";
      case MAP -> "mcbi.answers.nearest.found_from_map";
    };
  }

  private static ChatText moreLine(int more) {
    return more == 1
        ? new ChatText.Translated("mcbi.answers.structures.one_more")
        : new ChatText.Translated("mcbi.answers.structures.more", new ChatText.Plain(more));
  }

  private static ChatText dimensionList(Set<String> dimensions) {
    return ChatText.joined(dimensions.stream().map(DimensionNames::name).toList());
  }
}
