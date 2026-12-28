package ai.mcbi.journal;

import ai.mcbi.places.PlaceName;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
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
  private final Map<Place, PortalStar> portalStars = new LinkedHashMap<>();
  private final List<ContainerContents> containers = new ArrayList<>();
  private final Map<ChunkPosition, Integer> secondsByChunk = new LinkedHashMap<>();
  private final Map<ChunkPosition, NamedPlace> namedPlaces = new LinkedHashMap<>();
  private final Map<String, VillagerTrades> tradesByVillager = new LinkedHashMap<>();
  private final Map<String, VillagerSighting> sightingByVillager = new LinkedHashMap<>();
  // Latest last.
  private final Map<Place, ContainerPlaced> placedContainers = new LinkedHashMap<>();
  // The blocks of containers the player put an item into.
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
      case PortalStar star -> putPortalStar(star);
      case ContainerContents contents -> putContainer(contents);
      case ContainerGone gone -> removeContainer(gone.places());
      case ContainerPlaced placed -> putPlacedContainer(placed);
      case ContainerFilled filled -> filledContainers.addAll(filled.places());
      case EnderChestContents contents -> putEnderChest(contents);
      case ChunkTime time -> addSeconds(time.chunkSeconds());
      case WorldRecord changed -> putWorld(changed);
      // Kept only in the log, since they grow for as long as the world is played. SessionReader
      // reads the sessions there, and no answer reads the trail.
      case TrailPoint point -> true;
      case SessionStart start -> true;
      case SessionEnd end -> true;
      case VillagerTrades trades -> putTrades(trades);
      case VillagerSighting sighting -> putSighting(sighting);
      case NamedPlace place -> putNamedPlace(place);
    };
  }

  public List<ChunkLoaded> chunks() {
    return List.copyOf(chunks.values());
  }

  public boolean hasChunk(ChunkPosition position) {
    return chunks.containsKey(position);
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

  // The latest line of each place, also where the star was taken away. In the log's order.
  public List<PortalStar> portalStars() {
    return List.copyOf(portalStars.values());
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
            placedContainers.keySet().stream().map(List::of),
            filledContainers.stream().map(List::of))
        .flatMap(places -> places)
        .distinct()
        .toList();
  }

  // Single-player also when the world is open to LAN.
  public boolean isSinglePlayer() {
    return world().isEmpty() || world().get().world().kind() == WorldKind.SINGLE_PLAYER;
  }

  // The recorded containers and, without items, those the player placed and has not opened. On a
  // server or Realm, only those with a sign that they are the player's: a journal from before the
  // signs also holds containers the player only looked into.
  public List<ContainerContents> playersContainers() {
    final List<ContainerContents> players = new ArrayList<>(containers);
    if (!isSinglePlayer()) {
      players.removeIf(container -> !hasPlayerSign(container.places()));
    }
    final Set<Place> counted = new HashSet<>();
    players.forEach(container -> counted.addAll(container.places()));
    // Latest first: the second half of a double chest names both halves, the first only itself.
    for (ContainerPlaced placed : placedContainers().reversed()) {
      if (Collections.disjoint(counted, placed.places())) {
        players.add(placed.unopened());
        counted.addAll(placed.places());
      }
    }
    return List.copyOf(players);
  }

  // Whether the player placed the container or put an item into it. On a shared world, only such a
  // container is the player's.
  public boolean hasPlayerSign(List<Place> places) {
    return places.stream()
        .anyMatch(place -> placedContainers.containsKey(place) || filledContainers.contains(place));
  }

  public List<ContainerPlaced> placedContainers() {
    return List.copyOf(placedContainers.values());
  }

  public List<Place> filledContainers() {
    return List.copyOf(filledContainers);
  }

  // The latest trades of each villager.
  public List<VillagerTrades> villagerTrades() {
    return List.copyOf(tradesByVillager.values());
  }

  // Each villager not known to be gone, where it was last seen.
  public List<KnownVillager> villagers() {
    final List<KnownVillager> villagers = new ArrayList<>();
    lastPlaces()
        .forEach((villagerId, last) -> {
          if (!last.isGone()) {
            villagers.add(new KnownVillager(tradesByVillager.get(villagerId), last.place()));
          }
        });
    return villagers;
  }

  // By villager id, for every villager with recorded trades.
  public Map<String, LastPlace> lastPlaces() {
    final Map<String, LastPlace> places = new LinkedHashMap<>();
    tradesByVillager.forEach((villagerId, trades) -> places.put(villagerId, lastPlace(trades)));
    return places;
  }

  // The newest line for each villager, whether its trades are recorded or not.
  public List<VillagerSighting> villagerSightings() {
    return List.copyOf(sightingByVillager.values());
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
    final StructureKey key = StructureKey.of(sighting);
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
    if (enderChest.isPresent() && !contents.replaces(enderChest.get())) {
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
      isChanged |= placedContainers.remove(places.getFirst()) != null;
      forgetOtherHalf(places.getFirst());
      isChanged |= filledContainers.remove(places.getFirst());
    }
    return isChanged;
  }

  // Always logged: a container is placed only where none stood, so what was known there is out of
  // date.
  private boolean putPlacedContainer(ContainerPlaced placed) {
    containers.removeIf(existing -> existing.places().contains(placed.place()));
    forgetOtherHalf(placed.place());
    filledContainers.remove(placed.place());
    placedContainers.remove(placed.place());
    placedContainers.put(placed.place(), placed);
    return true;
  }

  // The chest at place no longer joins the one beside it.
  private void forgetOtherHalf(Place place) {
    placedContainers.replaceAll((position, placed) ->
        placed.otherHalf().equals(Optional.of(place)) ? placed.withoutOtherHalf() : placed);
  }

  // Always logged: each opening of a villager's screen is an event of its own.
  private boolean putTrades(VillagerTrades trades) {
    final VillagerTrades recorded = tradesByVillager.get(trades.villagerId());
    if (recorded == null || !trades.time().isBefore(recorded.time())) {
      tradesByVillager.put(trades.villagerId(), trades);
    }
    return true;
  }

  // Always logged, as trades are. A line from another computer can be older than the one held.
  private boolean putSighting(VillagerSighting sighting) {
    final VillagerSighting recorded = sightingByVillager.get(sighting.villagerId());
    if (recorded == null || !sighting.time().isBefore(recorded.time())) {
      sightingByVillager.put(sighting.villagerId(), sighting);
    }
    return true;
  }

  // Trades opened after the newest sighting say where the villager is themselves.
  private LastPlace lastPlace(VillagerTrades trades) {
    final VillagerSighting sighting = sightingByVillager.get(trades.villagerId());
    if (sighting == null || sighting.time().isBefore(trades.time())) {
      return new LastPlace(trades.place(), false, trades.time());
    }
    return switch (sighting) {
      case VillagerSeen seen -> new LastPlace(seen.place(), false, seen.time());
      case VillagerGone gone -> new LastPlace(trades.place(), true, gone.time());
    };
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

  // A line from another computer can be older than the one held. Of two with the same time, the
  // later one in the log counts, so the latest goes last.
  private boolean putPortalStar(PortalStar star) {
    final PortalStar recorded = portalStars.get(star.place());
    if (recorded == null || !star.time().isBefore(recorded.time())) {
      portalStars.remove(star.place());
      portalStars.put(star.place(), star);
    }
    return true;
  }

  private record LocatedKey(String id, String dimension, int x, int z) {}
}
