package ai.mcbi.places;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SavedPlaceNamesTest {
  private static final Instant NOW = Instant.parse("2026-12-13T10:15:30Z");
  private static final Optional<String> SHARING = Optional.of("token-1");
  private static final PlaceName BASE = new PlaceName("Main base", PlaceKind.BASE);
  private static final PlaceName MINE = new PlaceName("Iron mine", PlaceKind.MINE);
  private static final PlaceKey FIRST = new PlaceKey("minecraft:overworld", 0, 3);
  private static final PlaceKey SECOND = new PlaceKey("minecraft:overworld", -10, 3);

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
    final var saved = new SavedPlaceNames(Optional.empty(), Map.of(FIRST, BASE));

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
    final var saved = new SavedPlaceNames(Optional.empty(), Map.of(FIRST, BASE));

    final SavedPlaceNames named =
        saved.withNames(List.of(FIRST, SECOND), List.of(Optional.of(MINE), Optional.of(MINE)));

    assertEquals(Optional.of(BASE), named.nameOf(FIRST));
    assertEquals(Optional.of(MINE), named.nameOf(SECOND));
    assertEquals(
        Optional.empty(),
        saved.withNames(List.of(SECOND), List.of(Optional.empty())).nameOf(SECOND));
  }

  @Test
  void namesAndTheLastRequestAreWrittenAndReadBack() {
    final var saved = new SavedPlaceNames(Optional.of(NOW), Map.of(FIRST, BASE, SECOND, MINE));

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
            "{\"schema_version\": 1, \"names\": [{\"dimension_type\": \"minecraft:overworld\"}]}",
            "{\"schema_version\": 1, \"names\": [{\"dimension_type\": \"minecraft:overworld\","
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
}
