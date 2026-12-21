package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EventLogTest {
  private static final Instant TIME = Instant.parse("2026-12-13T10:15:30Z");
  private static final String LAPTOP = "laptop-1";
  private static final String DESKTOP = "desktop-1";
  private static final String WORLD = "world-1";
  private static final String COPY = "world-2";

  @TempDir Path folder;

  @Test
  void linesBelongToTheWorldRecordBeforeThemAndMergedLinesToTheComputerTheyName()
      throws IOException {
    write(
        own(1),
        record(LAPTOP, WORLD),
        own(2),
        merged(DESKTOP, 3),
        own(4),
        record(DESKTOP, WORLD),
        own(5));

    assertEquals(
        List.of(LAPTOP, LAPTOP, LAPTOP, DESKTOP, LAPTOP, DESKTOP, DESKTOP), owners(0, LAPTOP));
  }

  @Test
  void aCopiedWorldsWholeLogBelongsToTheComputerThatCopiedIt() throws IOException {
    write(
        record(DESKTOP, WORLD),
        own(1),
        record(LAPTOP, WORLD),
        merged(DESKTOP, 2),
        record(LAPTOP, COPY),
        merged(DESKTOP, 3));

    assertEquals(List.of(LAPTOP, LAPTOP, LAPTOP, LAPTOP, LAPTOP, DESKTOP), owners(0, LAPTOP));
    // As after a first batch that ended inside the copied part.
    assertEquals(List.of(LAPTOP, LAPTOP, LAPTOP, DESKTOP), owners(ends(0).get(1), LAPTOP));
  }

  @Test
  void aLogReadFromAnOffsetStartsWithThisComputersLines() throws IOException {
    write(record(LAPTOP, WORLD), own(1), own(2), record(DESKTOP, WORLD), own(3));
    final long afterFirstTwo = ends(0).get(1);

    assertEquals(List.of(LAPTOP, DESKTOP, DESKTOP), owners(afterFirstTwo, LAPTOP));
    assertEquals(ends(0).subList(2, 5), ends(afterFirstTwo));
  }

  @Test
  void onlyTheEndOfALineIsOne() throws IOException {
    write(own(1), own(2));
    final long end = ends(0).getFirst();
    final Path log = folder.resolve(JournalStore.EVENTS_FILE);

    assertTrue(EventLog.isLineEnd(log, 0));
    assertTrue(EventLog.isLineEnd(log, end));
    assertFalse(EventLog.isLineEnd(log, end - 1));
    assertFalse(EventLog.isLineEnd(log, 100_000));
  }

  private Path log() {
    return folder.resolve(JournalStore.EVENTS_FILE);
  }

  private List<String> owners(long from, String thisDevice) throws IOException {
    final List<String> owners = new ArrayList<>();
    EventLog.read(
        log(), from, EventLog.findOrigin(log(), thisDevice), line -> owners.add(line.deviceId()));
    return owners;
  }

  private List<Long> ends(long from) throws IOException {
    final List<Long> ends = new ArrayList<>();
    EventLog.read(log(), from, EventLog.findOrigin(log(), LAPTOP), line -> ends.add(line.end()));
    return ends;
  }

  private void write(String... lines) throws IOException {
    Files.writeString(folder.resolve(JournalStore.EVENTS_FILE), String.join("\n", lines) + "\n");
  }

  private static String own(int x) {
    return JournalFile.eventLine(chunk(x), 1);
  }

  private static String merged(String deviceId, int x) {
    return JournalFile.mergedLine(new DeviceEvent(deviceId, chunk(x)), 1);
  }

  private static ChunkLoaded chunk(int x) {
    return new ChunkLoaded(TIME, "minecraft:overworld", x, 0, List.of("minecraft:plains"));
  }

  private static String record(String deviceId, String worldId) {
    final var world =
        new WorldInfo(worldId, WorldKind.SINGLE_PLAYER, "Wörld", "26.4.1", Optional.of(1L));
    return JournalFile.eventLine(new WorldRecord(TIME, deviceId, world), 1);
  }
}
