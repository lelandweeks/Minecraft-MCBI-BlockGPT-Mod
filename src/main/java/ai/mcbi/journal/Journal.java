package ai.mcbi.journal;

import ai.mcbi.places.PlaceName;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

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
  private final Map<String, VillagerTrades> tradesByVillager = new LinkedHashMap<>();
  // The blocks of containers the player placed, and of those they put an item into.
  private final Set<Place> placedContainers = new LinkedHashSet<>();
  private final Set<Place> filledContainers = new LinkedHashSet<>();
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
      case ContainerGone gone -> removeContainer(gone.places());
      case ContainerPlaced placed -> placedContainers.add(placed.place());
      case ContainerFilled filled -> filledContainers.addAll(filled.places());
      case EnderChestContents contents -> putEnderChest(contents);
      case ChunkTime time -> addSeconds(time.chunkSeconds());
      case WorldRecord changed -> putWorld(changed);
      // Kept only in the log: no answer reads the trail or the sessions, and they grow for as long
      // as the world is played.
      case TrailPoint point -> true;
      case SessionStart start -> true;
      case SessionEnd end -> true;
      case VillagerTrades trades -> putTrades(trades);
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

  // The places of each container record, and each place with a sign that the container is the
  // player's, for checking whether their blocks are still there.
  public List<List<Place>> containerPlaces() {
    return Stream.of(
            containers.stream().map(ContainerContents::places),
            placedContainers.stream().map(List::of),
            filledContainers.stream().map(List::of))
        .flatMap(places -> places)
        .distinct()
        .toList();
  }

  // Single-player also when the world is open to LAN.
  public boolean isSinglePlayer() {
    return world().isEmpty() || world().get().world().kind() == WorldKind.SINGLE_PLAYER;
  }

  // On a server or Realm, those with a sign that they are the player's. A journal from before the
  // signs also holds containers the player only looked into.
  public List<ContainerContents> playersContainers() {
    if (isSinglePlayer()) {
      return containers();
    }
    return containers.stream().filter(container -> hasPlayerSign(container.places())).toList();
  }

  // Whether the player placed the container or put an item into it. On a shared world, only such a
  // container is the player's.
  public boolean hasPlayerSign(List<Place> places) {
    return places.stream()
        .anyMatch(place -> placedContainers.contains(place) || filledContainers.contains(place));
  }

  public List<Place> placedContainers() {
    return List.copyOf(placedContainers);
  }

  public List<Place> filledContainers() {
    return List.copyOf(filledContainers);
  }

  // The latest trades of each villager.
  public List<VillagerTrades> villagerTrades() {
    return List.copyOf(tradesByVillager.values());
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

  // Two places say that a double chest no longer stands, though one half may, so only the record
  // goes. One place says that nothing stands there, and ends the signs too.
  private boolean removeContainer(List<Place> places) {
    boolean isChanged =
        containers.removeIf(existing -> !Collections.disjoint(existing.places(), places));
    if (places.size() == 1) {
      isChanged |= placedContainers.remove(places.getFirst());
      isChanged |= filledContainers.remove(places.getFirst());
    }
    return isChanged;
  }

  // Always logged: each opening of a villager's screen is an event of its own.
  private boolean putTrades(VillagerTrades trades) {
    final VillagerTrades recorded = tradesByVillager.get(trades.villagerId());
    if (recorded == null || !trades.time().isBefore(recorded.time())) {
      tradesByVillager.put(trades.villagerId(), trades);
    }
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
