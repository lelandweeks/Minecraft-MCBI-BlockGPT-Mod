package ai.mcbi.journal;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Not thread-safe: JournalStore keeps each journal on its own thread.
public final class Journal {
  private final Map<ChunkKey, ChunkVisit> chunks = new LinkedHashMap<>();
  private final Map<StructureKey, StructureSighting> structures = new LinkedHashMap<>();
  private final List<Death> deaths = new ArrayList<>();
  private final List<PortalTrip> portalTrips = new ArrayList<>();
  private final List<ContainerContents> containers = new ArrayList<>();
  private Optional<List<StoredItem>> enderChest = Optional.empty();
  private boolean hasUnsavedChanges;

  // A chunk keeps the biomes of its first visit.
  public void addChunk(ChunkVisit visit) {
    final var key = new ChunkKey(visit.dimension(), visit.x(), visit.z());
    if (chunks.putIfAbsent(key, visit) == null) {
      hasUnsavedChanges = true;
    }
  }

  // A structure keeps the time it was first seen.
  public void addStructure(StructureSighting sighting) {
    final var key =
        new StructureKey(
            sighting.id(), sighting.dimension(), sighting.startChunkX(), sighting.startChunkZ());
    if (structures.putIfAbsent(key, sighting) == null) {
      hasUnsavedChanges = true;
    }
  }

  public void addDeath(Death death) {
    deaths.add(death);
    hasUnsavedChanges = true;
  }

  public void addPortalTrip(PortalTrip trip) {
    portalTrips.add(trip);
    hasUnsavedChanges = true;
  }

  // A record with places replaces every earlier record sharing one of them, so a chest that was
  // joined or split replaces its old record. A record without places is kept unless it repeats one.
  public void putContainer(ContainerContents contents) {
    if (contents.places().isEmpty() && containers.contains(contents)) {
      return;
    }
    if (!contents.places().isEmpty()) {
      containers.removeIf(existing -> !Collections.disjoint(existing.places(), contents.places()));
    }
    containers.add(contents);
    hasUnsavedChanges = true;
  }

  public void putEnderChest(List<StoredItem> items) {
    enderChest = Optional.of(List.copyOf(items));
    hasUnsavedChanges = true;
  }

  public List<ChunkVisit> chunks() {
    return List.copyOf(chunks.values());
  }

  public List<StructureSighting> structures() {
    return List.copyOf(structures.values());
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

  public Optional<List<StoredItem>> enderChest() {
    return enderChest;
  }

  // The ender chest counts as one container.
  public JournalCounts counts() {
    final int biomes =
        (int) chunks.values().stream().flatMap(visit -> visit.biomes().stream()).distinct().count();
    final int enderChests = enderChest.isPresent() ? 1 : 0;
    return new JournalCounts(
        chunks.size(),
        biomes,
        structures.size(),
        deaths.size(),
        portalTrips.size(),
        containers.size() + enderChests);
  }

  public boolean hasUnsavedChanges() {
    return hasUnsavedChanges;
  }

  public void markSaved() {
    hasUnsavedChanges = false;
  }

  private record ChunkKey(String dimension, int x, int z) {}

  private record StructureKey(String id, String dimension, int startChunkX, int startChunkZ) {}
}
