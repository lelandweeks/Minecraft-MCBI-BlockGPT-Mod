package ai.mcbi.places;

import static ai.mcbi.net.JsonFields.stringField;
import static ai.mcbi.net.JsonFields.wholeNumberField;

import ai.mcbi.answers.FavoritePlace;
import ai.mcbi.answers.FavoritePlaces;
import ai.mcbi.journal.BlockBox;
import ai.mcbi.journal.ChunkLoaded;
import ai.mcbi.journal.ChunkPosition;
import ai.mcbi.journal.ContainerContents;
import ai.mcbi.journal.Journal;
import ai.mcbi.journal.StoredItem;
import ai.mcbi.journal.StructureSighting;
import ai.mcbi.share.ItemCount;
import ai.mcbi.structures.FoundStructure;
import ai.mcbi.structures.StructureNames;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.TreeSet;

// What is sent about one favorite place so BlockGPT can name it. Never a position or the
// dimension's id, which on some servers is the world's name. docs/what-is-sent.md lists every
// field; change both together.
public record PlaceDetails(
    String dimensionType,
    long seconds,
    SortedMap<String, Integer> containers,
    List<ItemCount> items,
    List<String> biomes,
    List<String> structures) {
  // The most items mcbi.ai takes for one place.
  private static final int MAX_ITEMS = 20;

  // Set by the game.
  private static final int CHUNK_SIZE = 16;

  public PlaceDetails {
    containers = Collections.unmodifiableSortedMap(new TreeMap<>(containers));
    items = List.copyOf(items);
    biomes = List.copyOf(biomes);
    structures = List.copyOf(structures);
  }

  public static PlaceDetails describe(
      FavoritePlace place, String dimensionType, Journal journal, StructureNames names) {
    final List<ContainerContents> containers =
        FavoritePlaces.containersIn(place.chunks(), journal.playersContainers());
    final SortedMap<String, Integer> containersByBlock = new TreeMap<>();
    for (ContainerContents container : containers) {
      containersByBlock.merge(container.blockId(), 1, Integer::sum);
    }
    return new PlaceDetails(
        dimensionType,
        place.seconds(),
        containersByBlock,
        mostCommonItems(containers),
        biomes(place, journal),
        structureGroups(place, journal, names));
  }

  JsonObject toJson() {
    final var containerCounts = new JsonObject();
    containers.forEach(containerCounts::addProperty);
    final var itemCounts = new JsonArray();
    items.forEach(item -> itemCounts.add(item.toJson()));
    final var biomeIds = new JsonArray();
    biomes.forEach(biomeIds::add);
    final var groupKeys = new JsonArray();
    structures.forEach(groupKeys::add);
    final var object = new JsonObject();
    object.addProperty("dimension", dimensionType);
    object.addProperty("seconds", seconds);
    object.add("containers", containerCounts);
    object.add("items", itemCounts);
    object.add("biomes", biomeIds);
    object.add("structures", groupKeys);
    return object;
  }

  // Ties go in id order, so the same journal always sends the same items.
  private static List<ItemCount> mostCommonItems(List<ContainerContents> containers) {
    final Map<String, Long> countsById = new HashMap<>();
    for (ContainerContents container : containers) {
      for (StoredItem item : container.items()) {
        final JsonObject stack = JsonParser.parseString(item.json()).getAsJsonObject();
        countsById.merge(stringField(stack, "id").orElseThrow(), count(stack), Long::sum);
      }
    }
    return countsById.entrySet().stream()
        .map(entry -> new ItemCount(entry.getKey(), entry.getValue()))
        .sorted(Comparator.comparingLong(ItemCount::count).reversed().thenComparing(ItemCount::id))
        .limit(MAX_ITEMS)
        .toList();
  }

  // The game's item codec reads a stack without a count as one item.
  private static long count(JsonObject stack) {
    return wholeNumberField(stack, "count", 1, Integer.MAX_VALUE).orElse(1);
  }

  private static List<String> biomes(FavoritePlace place, Journal journal) {
    final Set<String> biomes = new TreeSet<>();
    for (ChunkLoaded chunk : journal.chunks()) {
      if (place.chunks().contains(new ChunkPosition(chunk.dimension(), chunk.x(), chunk.z()))) {
        biomes.addAll(chunk.biomes());
      }
    }
    return List.copyOf(biomes);
  }

  // A structure in no seed map group, such as another mod's, is left out.
  private static List<String> structureGroups(
      FavoritePlace place, Journal journal, StructureNames names) {
    final Set<String> groups = new TreeSet<>();
    for (StructureSighting structure : journal.structures()) {
      if (reaches(structure, place)) {
        final var found = new FoundStructure(structure.id(), structure.hasShip().orElse(false));
        names.groupByKey(names.kindOf(found).key()).ifPresent(group -> groups.add(group.key()));
      }
    }
    return List.copyOf(groups);
  }

  private static boolean reaches(StructureSighting structure, FavoritePlace place) {
    final BlockBox box = structure.box();
    return place.chunks().stream()
        .anyMatch(chunk ->
            chunk.dimension().equals(structure.dimension())
                && chunk.x() >= Math.floorDiv(box.minX(), CHUNK_SIZE)
                && chunk.x() <= Math.floorDiv(box.maxX(), CHUNK_SIZE)
                && chunk.z() >= Math.floorDiv(box.minZ(), CHUNK_SIZE)
                && chunk.z() <= Math.floorDiv(box.maxZ(), CHUNK_SIZE));
  }
}
