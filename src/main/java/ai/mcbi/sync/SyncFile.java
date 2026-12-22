package ai.mcbi.sync;

import static ai.mcbi.net.JsonFields.booleanField;
import static ai.mcbi.net.JsonFields.parseObject;
import static ai.mcbi.net.JsonFields.stringField;
import static ai.mcbi.net.JsonFields.wholeNumberField;

import ai.mcbi.Mcbi;
import ai.mcbi.journal.EventLog;
import ai.mcbi.journal.JournalStore;
import ai.mcbi.journal.ReplacedFile;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

// sync.json in a world's journal folder, described in docs/journal-format.md; change both together.
// Journal thread only.
public final class SyncFile {
  public static final String NAME = "sync.json";
  private static final int SCHEMA_VERSION = 1;

  private SyncFile() {}

  // Starts over when the file is missing or broken, belongs to another scope, or does not fit the
  // log beside it. A deleted world stays deleted whatever the scope, until the player lets it sync
  // again.
  public static SyncState read(Path folder, SyncScope scope) {
    final Path path = folder.resolve(NAME);
    if (Files.notExists(path)) {
      return SyncState.start(scope);
    }
    try {
      final Optional<SyncState> saved =
          parseObject(Files.readString(path)).flatMap(SyncFile::parse);
      final boolean isDeleted =
          saved.isPresent()
              && saved.get().isDeleted()
              && saved.get().scope().worldId().equals(scope.worldId());
      if (isDeleted) {
        return SyncState.deleted(scope);
      }
      final boolean isUsable =
          saved.isPresent()
              && saved.get().scope().equals(scope)
              && EventLog.isLineEnd(
                  folder.resolve(JournalStore.EVENTS_FILE),
                  saved.get().progress().confirmedBytes());
      return isUsable ? saved.get() : SyncState.start(scope);
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not read {}: {}", path, exception.toString());
      return SyncState.start(scope);
    }
  }

  // False when the file could not be written; the reason is logged. Does not create the folder: the
  // world may have been deleted since it was closed.
  public static boolean save(Path folder, SyncState state) {
    final var root = new JsonObject();
    root.addProperty("schema_version", SCHEMA_VERSION);
    root.addProperty("link_id", state.scope().linkId());
    root.addProperty("world_id", state.scope().worldId());
    root.addProperty("device_id", state.scope().deviceId());
    root.addProperty("confirmed_event", state.progress().confirmedEvent());
    root.addProperty("sent_event", state.progress().sentEvent());
    root.addProperty("confirmed_bytes", state.progress().confirmedBytes());
    state.cursor().ifPresent(cursor -> root.addProperty("cursor", cursor));
    root.addProperty("deleted", state.isDeleted());
    final Path path = folder.resolve(NAME);
    try {
      ReplacedFile.write(path, root.toString());
      return true;
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not write {}: {}", path, exception.toString());
      return false;
    }
  }

  private static Optional<SyncState> parse(JsonObject root) {
    final Optional<String> linkId = stringField(root, "link_id");
    final Optional<String> worldId = stringField(root, "world_id");
    final Optional<String> deviceId = stringField(root, "device_id");
    final Optional<Integer> confirmed = count(root, "confirmed_event");
    final Optional<Integer> sent = count(root, "sent_event");
    // A log past 2 GB could not be read whole either.
    final Optional<Integer> bytes = count(root, "confirmed_bytes");
    final Optional<Boolean> isDeleted = booleanField(root, "deleted");
    if (wholeNumberField(root, "schema_version", SCHEMA_VERSION, SCHEMA_VERSION).isEmpty()
        || linkId.isEmpty()
        || worldId.isEmpty()
        || deviceId.isEmpty()
        || confirmed.isEmpty()
        || sent.isEmpty()
        || bytes.isEmpty()
        || isDeleted.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(
        new SyncState(
            new SyncScope(linkId.get(), worldId.get(), deviceId.get()),
            new SyncProgress(confirmed.get(), sent.get(), bytes.get()),
            stringField(root, "cursor"),
            isDeleted.get()));
  }

  private static Optional<Integer> count(JsonObject root, String name) {
    return wholeNumberField(root, name, 0, Integer.MAX_VALUE);
  }
}
