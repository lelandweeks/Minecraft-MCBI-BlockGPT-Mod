package ai.mcbi.answers;

import ai.mcbi.journal.ChunkPosition;
import ai.mcbi.journal.ChunkSeconds;
import ai.mcbi.journal.ContainerContents;
import ai.mcbi.journal.Place;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class FavoritePlaces {
  // Chosen: more than passing through a chunk takes, so only chunks the player stays in count.
  public static final Duration COUNTING_TIME = Duration.ofMinutes(10);

  // Chosen: five places and the heading can be read at a glance in chat.
  private static final int MAX_PLACES = 5;

  private static final List<Step> NEIGHBOR_STEPS =
      List.of(
          new Step(-1, -1),
          new Step(-1, 0),
          new Step(-1, 1),
          new Step(0, -1),
          new Step(0, 1),
          new Step(1, -1),
          new Step(1, 0),
          new Step(1, 1));

  // Set by the game.
  private static final int CHUNK_SIZE = 16;
  private static final int CHUNK_CENTER = CHUNK_SIZE / 2;

  private FavoritePlaces() {}

  // Chunks with at least COUNTING_TIME that touch by a side or a corner, in one dimension, form a
  // place. Most time first.
  public static List<FavoritePlace> findFavorites(
      List<ChunkSeconds> chunkSeconds, List<ContainerContents> containers) {
    final Map<ChunkPosition, Integer> counting = new LinkedHashMap<>();
    for (ChunkSeconds chunk : chunkSeconds) {
      if (chunk.seconds() >= COUNTING_TIME.toSeconds()) {
        counting.put(chunk.chunk(), chunk.seconds());
      }
    }
    final List<FavoritePlace> places = new ArrayList<>();
    final Set<ChunkPosition> placed = new HashSet<>();
    for (ChunkPosition chunk : counting.keySet()) {
      if (placed.add(chunk)) {
        places.add(describePlace(collectTouching(chunk, counting, placed), counting, containers));
      }
    }
    places.sort(
        Comparator.comparingLong(FavoritePlace::seconds)
            .reversed()
            .thenComparing(FavoritePlace::dimension)
            .thenComparingInt(FavoritePlace::x)
            .thenComparingInt(FavoritePlace::z));
    return List.copyOf(places.subList(0, Math.min(MAX_PLACES, places.size())));
  }

  // A double chest is one record.
  public static List<ContainerContents> containersIn(
      Set<ChunkPosition> chunks, List<ContainerContents> containers) {
    return containers.stream()
        .filter(container ->
            container.places().stream().anyMatch(place -> chunks.contains(chunkOf(place))))
        .toList();
  }

  // first is already in placed; every chunk this adds to the place is added to placed too.
  private static List<ChunkPosition> collectTouching(
      ChunkPosition first, Map<ChunkPosition, Integer> counting, Set<ChunkPosition> placed) {
    final List<ChunkPosition> place = new ArrayList<>();
    final Deque<ChunkPosition> waiting = new ArrayDeque<>(List.of(first));
    while (!waiting.isEmpty()) {
      final ChunkPosition chunk = waiting.removeFirst();
      place.add(chunk);
      waiting.addAll(takeUnplacedNeighbors(chunk, counting, placed));
    }
    return place;
  }

  // Marks each returned chunk as placed.
  private static List<ChunkPosition> takeUnplacedNeighbors(
      ChunkPosition chunk, Map<ChunkPosition, Integer> counting, Set<ChunkPosition> placed) {
    final List<ChunkPosition> taken = new ArrayList<>();
    for (Step step : NEIGHBOR_STEPS) {
      final var neighbor =
          new ChunkPosition(chunk.dimension(), chunk.x() + step.x(), chunk.z() + step.z());
      if (counting.containsKey(neighbor) && placed.add(neighbor)) {
        taken.add(neighbor);
      }
    }
    return taken;
  }

  private static FavoritePlace describePlace(
      List<ChunkPosition> chunks,
      Map<ChunkPosition, Integer> counting,
      List<ContainerContents> containers) {
    long seconds = 0;
    for (ChunkPosition chunk : chunks) {
      seconds += counting.get(chunk);
    }
    // Ties go to the lowest x, then z, so the same journal always gives the same position.
    final ChunkPosition busiest =
        chunks.stream()
            .max(
                Comparator.comparingInt((ChunkPosition chunk) -> counting.get(chunk))
                    .thenComparing(Comparator.comparingInt(ChunkPosition::x).reversed())
                    .thenComparing(Comparator.comparingInt(ChunkPosition::z).reversed()))
            .orElseThrow();
    final Set<ChunkPosition> placeChunks = Set.copyOf(chunks);
    return new FavoritePlace(
        busiest,
        busiest.x() * CHUNK_SIZE + CHUNK_CENTER,
        busiest.z() * CHUNK_SIZE + CHUNK_CENTER,
        seconds,
        containersIn(placeChunks, containers).size(),
        placeChunks);
  }

  private static ChunkPosition chunkOf(Place place) {
    return new ChunkPosition(
        place.dimension(),
        Math.floorDiv(place.x(), CHUNK_SIZE),
        Math.floorDiv(place.z(), CHUNK_SIZE));
  }

  private record Step(int x, int z) {}
}
