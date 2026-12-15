package ai.mcbi.answers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ai.mcbi.journal.ChunkPosition;
import ai.mcbi.journal.ChunkSeconds;
import ai.mcbi.journal.ContainerContents;
import ai.mcbi.journal.Place;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class FavoritePlacesTest {
  private static final String OVERWORLD = "minecraft:overworld";
  private static final String NETHER = "minecraft:the_nether";
  private static final Instant TIME = Instant.parse("2026-12-13T10:15:30Z");
  private static final int TEN_MINUTES = 600;

  @Test
  void chunksTouchingByASideFormOnePlaceCenteredOnItsBusiestChunk() {
    final List<ChunkSeconds> chunks =
        List.of(seconds(OVERWORLD, 0, 0, TEN_MINUTES), seconds(OVERWORLD, 1, 0, 2000));

    assertEquals(
        List.of(
            new FavoritePlace(
                chunk(OVERWORLD, 1, 0),
                24,
                8,
                2600,
                0,
                Set.of(chunk(OVERWORLD, 0, 0), chunk(OVERWORLD, 1, 0)))),
        FavoritePlaces.findFavorites(chunks, List.of()));
  }

  @Test
  void chunksTouchingByACornerFormOnePlace() {
    final List<ChunkSeconds> chunks =
        List.of(seconds(OVERWORLD, 0, 0, 900), seconds(OVERWORLD, -1, -1, 700));

    assertEquals(
        List.of(
            new FavoritePlace(
                chunk(OVERWORLD, 0, 0),
                8,
                8,
                1600,
                0,
                Set.of(chunk(OVERWORLD, 0, 0), chunk(OVERWORLD, -1, -1)))),
        FavoritePlaces.findFavorites(chunks, List.of()));
  }

  @Test
  void chunksTwoApartAreTwoPlaces() {
    final List<ChunkSeconds> chunks =
        List.of(seconds(OVERWORLD, 0, 0, 900), seconds(OVERWORLD, 2, 0, 700));

    assertEquals(2, FavoritePlaces.findFavorites(chunks, List.of()).size());
  }

  @Test
  void theSameChunkInTwoDimensionsIsTwoPlaces() {
    final List<ChunkSeconds> chunks =
        List.of(seconds(OVERWORLD, 3, 3, 700), seconds(NETHER, 3, 3, 900));

    assertEquals(
        List.of(oneChunk(chunk(NETHER, 3, 3), 900), oneChunk(chunk(OVERWORLD, 3, 3), 700)),
        FavoritePlaces.findFavorites(chunks, List.of()));
  }

  @Test
  void aChunkUnderTenMinutesNeitherCountsNorJoinsPlaces() {
    final List<ChunkSeconds> chunks =
        List.of(
            seconds(OVERWORLD, 0, 0, 900),
            seconds(OVERWORLD, 1, 0, TEN_MINUTES - 1),
            seconds(OVERWORLD, 2, 0, 900));

    assertEquals(
        List.of(oneChunk(chunk(OVERWORLD, 0, 0), 900), oneChunk(chunk(OVERWORLD, 2, 0), 900)),
        FavoritePlaces.findFavorites(chunks, List.of()));
  }

  @Test
  void placesAreRankedByTimeAndCappedAtFive() {
    final List<ChunkSeconds> chunks = new ArrayList<>();
    for (int i = 0; i < 7; i++) {
      chunks.add(seconds(OVERWORLD, i * 10, 0, TEN_MINUTES + i * 100));
    }

    final List<FavoritePlace> places = FavoritePlaces.findFavorites(chunks, List.of());

    assertEquals(5, places.size());
    assertEquals(
        List.of(1200L, 1100L, 1000L, 900L, 800L),
        places.stream().map(FavoritePlace::seconds).toList());
  }

  @Test
  void countsTheContainersStandingInAPlacesChunks() {
    final List<ChunkSeconds> chunks =
        List.of(seconds(OVERWORLD, 0, 0, 900), seconds(OVERWORLD, -1, 0, 900));
    final List<ContainerContents> containers =
        List.of(
            container(new Place(OVERWORLD, 3, 64, 3)),
            container(new Place(OVERWORLD, -1, 64, 5), new Place(OVERWORLD, 0, 64, 5)),
            container(new Place(OVERWORLD, -16, 64, 0)),
            container(new Place(OVERWORLD, -17, 64, 0)),
            container(new Place(NETHER, 3, 64, 3)));

    assertEquals(3, FavoritePlaces.findFavorites(chunks, containers).getFirst().containerCount());
  }

  private static ChunkPosition chunk(String dimension, int x, int z) {
    return new ChunkPosition(dimension, x, z);
  }

  private static FavoritePlace oneChunk(ChunkPosition chunk, long seconds) {
    return new FavoritePlace(
        chunk, chunk.x() * 16 + 8, chunk.z() * 16 + 8, seconds, 0, Set.of(chunk));
  }

  private static ChunkSeconds seconds(String dimension, int x, int z, int seconds) {
    return new ChunkSeconds(new ChunkPosition(dimension, x, z), seconds);
  }

  private static ContainerContents container(Place... places) {
    return new ContainerContents(TIME, List.of(places), "minecraft:chest", List.of());
  }
}
