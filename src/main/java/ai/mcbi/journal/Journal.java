package ai.mcbi.journal;

import ai.mcbi.places.PlaceName;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// The current state of one world's journal. Not thread-safe: JournalStore keeps each journal on
// its own thread.
public final class Journal {
  private final Map<ChunkPosition, ChunkLoaded> chunks = new LinkedHashMap<>();
  private final Map<StructureKey, StructureSighting> structures = new LinkedHashMap<>();
  private final Map<LocatedKey, LocatedStructure> locatedStructures = new LinkedHashMap<>();
  private final List<Death> deaths = new ArrayList<>();
  private final List<PortalTrip> portalTrips = new ArrayList<>();
  private final List<ContainerContents> containers = new ArrayList<>();
  private final Map<ChunkPosition, Integer> secondsByChunk = new LinkedHashMap<>();
  private final Map<ChunkPosition, NamedPlace> namedPlaces = new LinkedHashMap<>();
  private Optional<EnderChestContents> enderChest = Optional.empty();
  private Optional<WorldRecord> world = Optional.empty();

  // False when the event changes nothing, so it is left out of the log.
  public boolean apply(JournalEvent event) {
    return switch (event) {
      case ChunkLoaded chunk ->
          chunks.putIfAbsent(new ChunkPosition(chunk.dimension(), chunk.x(), chunk.z()), chunk)
              == null;
      case StructureSighting sighting -> addStructure(sighting);
      case LocatedStructure located ->
          locatedStructures.putIfAbsent(
                  new LocatedKey(located.id(), located.dimension(), located.x(), located.z()),
                  located)
              == null;
      case Death death -> deaths.add(death);
      case PortalTrip trip -> portalTrips.add(trip);
      case ContainerContents contents -> putContainer(contents);
      case ContainerGone gone ->
          containers.removeIf(existing -> !Collections.disjoint(existing.places(), gone.places()));
      case EnderChestContents contents -> putEnderChest(contents);
      case ChunkTime time -> addSeconds(time.chunkSeconds());
      case WorldRecord changed -> putWorld(changed);
      // Kept only in the log: no answer reads the trail, and it grows for as long as the world is
      // played.
      case TrailPoint point -> true;
      case NamedPlace place -> putNamedPlace(place);
    };
  }

  public List<ChunkLoaded> chunks() {
    return List.copyOf(chunks.values());
  }

  public List<StructureSighting> structures() {
    return List.copyOf(structures.values());
  }

  public List<LocatedStructure> locatedStructures() {
    return List.copyOf(locatedStructures.values());
  }

  public List<Death> deaths() {
    return List.copyOf(deaths);
  }

  public List<PortalTrip> portalTrips() {
    return List.copyOf(portalTrips);
  }

  public List<ContainerContents> containers() {
    return List.copyOf(containers);
  }

  // The total seconds spent in each chunk.
  public List<ChunkSeconds> chunkSeconds() {
    return secondsByChunk.entrySet().stream()
        .map(entry -> new ChunkSeconds(entry.getKey(), entry.getValue()))
        .toList();
  }

  // The places of each container record, for checking whether their blocks are still there.
  public List<List<Place>> containerPlaces() {
    return containers.stream().map(ContainerContents::places).toList();
  }

  public Optional<EnderChestContents> enderChest() {
    return enderChest;
  }

  // Empty in a journal no version of the mod that writes world records has opened.
  public Optional<WorldRecord> world() {
    return world;
  }

  public List<NamedPlace> namedPlaces() {
    return List.copyOf(namedPlaces.values());
  }

  // The names BlockGPT suggested, by the chunk its place had the most time in.
  public Map<ChunkPosition, PlaceName> placeNames() {
    final Map<ChunkPosition, PlaceName> names = new HashMap<>();
    namedPlaces.forEach((chunk, place) -> names.put(chunk, place.name()));
    return names;
  }

  // The ender chest is not a container here: it is one per world, not a block.
  public JournalCounts counts() {
    final int biomes =
        (int) chunks.values().stream().flatMap(chunk -> chunk.biomes().stream()).distinct().count();
    return new JournalCounts(
        chunks.size(),
        biomes,
        structures.size(),
        locatedStructures.size(),
        deaths.size(),
        portalTrips.size(),
        containers.size());
  }

  // Called directly only when reading state.json's chunk_seconds; log lines go through apply.
  boolean addSeconds(List<ChunkSeconds> chunks) {
    for (ChunkSeconds chunk : chunks) {
      secondsByChunk.merge(chunk.chunk(), chunk.seconds(), Integer::sum);
    }
    return !chunks.isEmpty();
  }

  // A structure keeps the time it was first seen. An End City recorded without ship information
  // takes it from the next sighting that has it.
  private boolean addStructure(StructureSighting sighting) {
    final var key =
        new StructureKey(
            sighting.id(), sighting.dimension(), sighting.startChunkX(), sighting.startChunkZ());
    final StructureSighting recorded = structures.get(key);
    if (recorded == null) {
      structures.put(key, sighting);
      return true;
    }
    if (recorded.hasShip().isPresent() || sighting.hasShip().isEmpty()) {
      return false;
    }
    structures.put(
        key,
        new StructureSighting(
            recorded.time(),
            sighting.id(),
            sighting.dimension(),
            sighting.startChunkX(),
            sighting.startChunkZ(),
            sighting.box(),
            sighting.hasShip()));
    return true;
  }

  // A record replaces every earlier record sharing one of its places, so a chest that was joined or
  // split replaces its old record. Contents equal to the current record change nothing.
  private boolean putContainer(ContainerContents contents) {
    final boolean isRepeat =
        containers.stream()
            .anyMatch(existing ->
                existing.places().equals(contents.places())
                    && existing.blockId().equals(contents.blockId())
                    && existing.items().equals(contents.items()));
    if (isRepeat) {
      return false;
    }
    containers.removeIf(existing -> !Collections.disjoint(existing.places(), contents.places()));
    containers.add(contents);
    return true;
  }

  private boolean putEnderChest(EnderChestContents contents) {
    if (enderChest.isPresent() && enderChest.get().items().equals(contents.items())) {
      return false;
    }
    enderChest = Optional.of(contents);
    return true;
  }

  private boolean putWorld(WorldRecord changed) {
    final boolean isSame =
        world.isPresent()
            && world.get().world().equals(changed.world())
            && world.get().deviceId().equals(changed.deviceId());
    if (isSame) {
      return false;
    }
    world = Optional.of(changed);
    return true;
  }

  // Two computers can name the same chunk; the later name stays.
  private boolean putNamedPlace(NamedPlace place) {
    final NamedPlace recorded = namedPlaces.get(place.chunk());
    if (recorded != null && !place.time().isAfter(recorded.time())) {
      return false;
    }
    namedPlaces.put(place.chunk(), place);
    return true;
  }

  private record StructureKey(String id, String dimension, int startChunkX, int startChunkZ) {}

  private record LocatedKey(String id, String dimension, int x, int z) {}
}
