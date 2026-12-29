package ai.mcbi.gametest;

import ai.mcbi.journal.JournalStore;
import ai.mcbi.journal.Place;
import ai.mcbi.pictures.PictureFolder;
import ai.mcbi.pictures.PictureSize;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

// A world's events.jsonl, described in docs/journal-format.md.
record MemoryLog(Path folder) {
  // Chosen: four times the 5 s after which JournalStore writes what it has recorded.
  private static final int WRITE_TIMEOUT_TICKS = 4 * 5 * 20;

  // The one the sample's world lines name. With another, the log would be a copy of a world.
  private static final String SAMPLE_WORLD_ID = "5a3b1f0e-7c2d-4e86-9b1a-0d2c4f6e8a10";

  static MemoryLog in(Path save) {
    return new MemoryLog(save.resolve("mcbi").resolve("journal"));
  }

  void waitForTypes(ClientGameTestContext context, Set<String> types) {
    try {
      context.waitFor(client -> writtenTypes().containsAll(types), WRITE_TIMEOUT_TICKS);
    } catch (AssertionError error) {
      throw new AssertionError("The log holds " + writtenTypes() + ", not all of " + types, error);
    }
  }

  // Whole lines only: the mod may be writing the last one.
  List<JsonObject> lines() {
    final String text = text();
    return text.substring(0, text.lastIndexOf('\n') + 1)
        .lines()
        .map(line -> JsonParser.parseString(line).getAsJsonObject())
        .toList();
  }

  // Empty before the mod has written anything.
  String text() {
    final Path log = folder.resolve(JournalStore.EVENTS_FILE);
    try {
      return Files.exists(log) ? Files.readString(log) : "";
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not read the world history", exception);
    }
  }

  // Waits until the mod has written everything about a world that was closed.
  void waitForClosed(ClientGameTestContext context) {
    context.waitFor(client -> isClosed(), WRITE_TIMEOUT_TICKS);
  }

  // The mod writes the state after the log's last lines.
  private boolean isClosed() {
    final Path state = folder.resolve(JournalStore.STATE_FILE);
    try {
      return writtenTypes().contains("session_end")
          && Files.exists(state)
          && Files.getLastModifiedTime(state)
                  .compareTo(Files.getLastModifiedTime(folder.resolve(JournalStore.EVENTS_FILE)))
              >= 0;
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not look at the world history", exception);
    }
  }

  // Puts the sample world's log in place of this one. The world is not open.
  void replaceWithSample() {
    try (InputStream sample =
        MemoryLog.class.getResourceAsStream("/world-answers/" + JournalStore.EVENTS_FILE)) {
      final byte[] lines = sample.readAllBytes();
      Files.write(folder.resolve(JournalStore.EVENTS_FILE), lines);
      Files.deleteIfExists(folder.resolve(JournalStore.STATE_FILE));
      Files.writeString(
          folder.resolveSibling("world.json"),
          "{\"schema_version\":1,\"world_id\":\"" + SAMPLE_WORLD_ID + "\"}");
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not write the sample world", exception);
    }
  }

  // A plain picture, as if the player had taken it. The world is not open.
  void addPicture(Place portal) {
    final var image =
        new BufferedImage(PictureSize.WIDTH, PictureSize.HEIGHT, BufferedImage.TYPE_INT_RGB);
    final Path file = new PictureFolder(folder).fileAt(portal);
    try {
      Files.createDirectories(file.getParent());
      ImageIO.write(image, "png", file.toFile());
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not write a portal picture", exception);
    }
  }

  static String type(JsonObject line) {
    return line.get("type").getAsString();
  }

  private Set<String> writtenTypes() {
    return lines().stream().map(MemoryLog::type).collect(Collectors.toSet());
  }
}
