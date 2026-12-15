package ai.mcbi.places;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ai.mcbi.answers.FavoritePlace;
import ai.mcbi.journal.ChunkPosition;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SavedPlaceNamesTest {
  private static final Instant NOW = Instant.parse("2026-12-13T10:15:30Z");
  private static final Optional<String> SHARING = Optional.of("token-1");
  private static final PlaceName BASE = new PlaceName("Main base", PlaceKind.BASE);
  private static final PlaceName MINE = new PlaceName("Iron mine", PlaceKind.MINE);
  private static final FavoritePlace FIRST = place("minecraft:overworld", 0);
  private static final FavoritePlace SECOND = place("minecraft:overworld", -10);

  @TempDir Path folder;

  @Test
  void aRequestIsDueWhenNoneWasEverMade() {
    assertTrue(SavedPlaceNames.NONE.isRequestDue(SHARING, List.of(FIRST), NOW));
  }

  @Test
  void noRequestIsDueWithoutSharing() {
    assertFalse(SavedPlaceNames.NONE.isRequestDue(Optional.empty(), List.of(FIRST), NOW));
  }

  @Test
  void noRequestIsDueWhenEveryPlaceHasAName() {
    final var saved = new SavedPlaceNames(Optional.empty(), Map.of(FIRST.busiestChunk(), BASE));

    assertFalse(saved.isRequestDue(SHARING, List.of(FIRST), NOW));
    assertTrue(saved.isRequestDue(SHARING, List.of(FIRST, SECOND), NOW));
    assertFalse(saved.isRequestDue(SHARING, List.of(), NOW));
  }

  @Test
  void aRequestIsDueOnlyOver24HoursAfterTheLast() {
    final Duration day = Duration.ofHours(24);

    assertFalse(
        SavedPlaceNames.NONE
            .withRequestAt(NOW.minus(day))
            .isRequestDue(SHARING, List.of(FIRST), NOW));
    assertTrue(
        SavedPlaceNames.NONE
            .withRequestAt(NOW.minus(day).minusSeconds(1))
            .isRequestDue(SHARING, List.of(FIRST), NOW));
  }

  @Test
  void aPlaceKeepsTheNameItHas() {
    final var saved = new SavedPlaceNames(Optional.empty(), Map.of(FIRST.busiestChunk(), BASE));

    final SavedPlaceNames named =
        saved.withNames(List.of(FIRST, SECOND), List.of(Optional.of(MINE), Optional.of(MINE)));

    assertEquals(Optional.of(BASE), named.nameOf(FIRST));
    assertEquals(Optional.of(MINE), named.nameOf(SECOND));
    assertEquals(
        Optional.empty(),
        saved.withNames(List.of(SECOND), List.of(Optional.empty())).nameOf(SECOND));
  }

  @Test
  void placesAtTheSameChunkOfTwoDimensionsKeepSeparateNames() {
    final FavoritePlace steves = place("minecraft:steves_world", 0);
    final FavoritePlace alexs = place("minecraft:alexs_world", 0);

    PlaceNamesFile.write(
        folder,
        SavedPlaceNames.NONE
            .withNames(List.of(steves), List.of(Optional.of(BASE)))
            .withNames(List.of(alexs), List.of(Optional.of(MINE))));

    final SavedPlaceNames saved = PlaceNamesFile.read(folder).orElseThrow();
    assertEquals(Optional.of(BASE), saved.nameOf(steves));
    assertEquals(Optional.of(MINE), saved.nameOf(alexs));
  }

  @Test
  void namesAndTheLastRequestAreWrittenAndReadBack() {
    final var saved =
        new SavedPlaceNames(
            Optional.of(NOW), Map.of(FIRST.busiestChunk(), BASE, SECOND.busiestChunk(), MINE));

    assertTrue(PlaceNamesFile.write(folder, saved));

    assertEquals(Optional.of(saved), PlaceNamesFile.read(folder));
  }

  @Test
  void aMissingFileHoldsNoNames() {
    assertEquals(Optional.of(SavedPlaceNames.NONE), PlaceNamesFile.read(folder));
  }

  @Test
  void aBrokenFileHoldsNoNames() throws IOException {
    for (String broken :
        List.of(
            "",
            "not json",
            "[]",
            "{\"schema_version\": 2, \"names\": []}",
            "{\"schema_version\": 1}",
            "{\"schema_version\": 1, \"last_request\": \"yesterday\", \"names\": []}",
            "{\"schema_version\": 1, \"names\": [{\"dimension\": \"minecraft:overworld\"}]}",
            "{\"schema_version\": 1, \"names\": [{\"dimension_type\": \"minecraft:overworld\","
                + " \"x\": 1, \"z\": 1, \"name\": \"Base\", \"kind\": \"base\"}]}",
            "{\"schema_version\": 1, \"names\": [{\"dimension\": \"minecraft:overworld\","
                + " \"x\": 1, \"z\": 1, \"name\": \"§cBase\", \"kind\": \"base\"}]}")) {
      Files.writeString(folder.resolve(PlaceNamesFile.NAME), broken);

      assertEquals(Optional.of(SavedPlaceNames.NONE), PlaceNamesFile.read(folder), broken);
    }
  }

  @Test
  void aFileTheDiskCannotReadIsNotTakenForOneWithNoNames() throws IOException {
    Files.createDirectory(folder.resolve(PlaceNamesFile.NAME));

    assertEquals(Optional.empty(), PlaceNamesFile.read(folder));
  }

  @Test
  void aDeletedWorldsFolderIsNotMadeAgain() {
    final Path deleted = folder.resolve("deleted");

    assertFalse(PlaceNamesFile.write(deleted, SavedPlaceNames.NONE));

    assertFalse(Files.exists(deleted));
  }

  private static FavoritePlace place(String dimension, int chunkX) {
    final var chunk = new ChunkPosition(dimension, chunkX, 3);
    return new FavoritePlace(chunk, chunkX * 16 + 8, 56, 900, 0, Set.of(chunk));
  }
}
