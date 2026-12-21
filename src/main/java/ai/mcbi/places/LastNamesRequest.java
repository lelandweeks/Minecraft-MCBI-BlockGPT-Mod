package ai.mcbi.places;

import static ai.mcbi.net.JsonFields.parseObject;
import static ai.mcbi.net.JsonFields.stringField;

import ai.mcbi.Mcbi;
import ai.mcbi.journal.ReplacedFile;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Optional;

// place_names.json in a world's journal folder: when the mod last asked mcbi.ai to name the world's
// favorite places. docs/journal-format.md describes it; change both together.
public final class LastNamesRequest {
  public static final String NAME = "place_names.json";
  private static final int SCHEMA_VERSION = 1;
  private static final String LAST_REQUEST = "last_request";

  // Chosen: places change slowly, and each request makes BlockGPT write.
  private static final Duration REQUEST_INTERVAL = Duration.ofHours(24);

  private LastNamesRequest() {}

  // A missing or broken file means the mod never asked. False when the disk fails, so a disk that
  // cannot keep the time never leads to a request for every list.
  public static boolean isLongEnoughAgo(Path folder, Instant now) {
    final Path path = folder.resolve(NAME);
    if (Files.notExists(path)) {
      return true;
    }
    try {
      final Optional<Instant> last =
          parseObject(Files.readString(path))
              .flatMap(root -> stringField(root, LAST_REQUEST))
              .flatMap(LastNamesRequest::time);
      return last.isEmpty() || Duration.between(last.get(), now).compareTo(REQUEST_INTERVAL) > 0;
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not read {}: {}", path, exception.toString());
      return false;
    }
  }

  // False when the file could not be written; the reason is logged. Does not create the folder: the
  // world may have been deleted since.
  public static boolean save(Path folder, Instant time) {
    final var root = new JsonObject();
    root.addProperty("schema_version", SCHEMA_VERSION);
    root.addProperty(LAST_REQUEST, time.toString());
    final Path path = folder.resolve(NAME);
    try {
      ReplacedFile.write(path, root.toString());
      return true;
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not write {}: {}", path, exception.toString());
      return false;
    }
  }

  private static Optional<Instant> time(String text) {
    try {
      return Optional.of(Instant.parse(text));
    } catch (DateTimeParseException exception) {
      return Optional.empty();
    }
  }
}
