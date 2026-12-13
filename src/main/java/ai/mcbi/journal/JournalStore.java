package ai.mcbi.journal;

import ai.mcbi.Mcbi;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

// Owns the open journal on a thread of its own, so no file work runs on a game thread.
public final class JournalStore {
  // Chosen: the most often a journal file is written while playing.
  private static final Duration SAVE_INTERVAL = Duration.ofSeconds(30);

  // Chosen: enough to write a large journal to a slow disk while the game closes.
  private static final Duration SHUTDOWN_WAIT = Duration.ofSeconds(10);

  private static final String TEMPORARY_SUFFIX = ".tmp";

  private final Path folder;
  private final ScheduledThreadPoolExecutor thread;

  // Everything below is read and written on the journal thread only.
  private Optional<OpenJournal> open = Optional.empty();
  private JournalStatus closedStatus = new JournalStatus.NotOpen();
  private boolean isSaveScheduled;
  private boolean hasSaveFailed;
  private long lastSaveNanos = System.nanoTime();

  public JournalStore(Path folder) {
    this.folder = folder;
    // Work handed over after shutdown is dropped: the game is closing and the last save has run.
    this.thread =
        new ScheduledThreadPoolExecutor(
            1,
            task -> Thread.ofPlatform().name("mcbi-journal").daemon().unstarted(task),
            new ThreadPoolExecutor.DiscardPolicy());
    this.thread.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);
  }

  public void open(WorldKey key) {
    thread.execute(() -> {
      closeOpenJournal();
      load(folder.resolve(key.fileName()));
    });
  }

  public void close() {
    thread.execute(this::closeOpenJournal);
  }

  // Ignored while no journal is open.
  public void record(Consumer<Journal> change) {
    thread.execute(() -> {
      if (open.isEmpty()) {
        return;
      }
      change.accept(open.get().journal());
      if (open.get().journal().hasUnsavedChanges()) {
        scheduleSave();
      }
    });
  }

  // The reply runs on the journal thread.
  public void status(Consumer<JournalStatus> reply) {
    thread.execute(() -> reply.accept(status()));
  }

  // Blocks until the last save is written, or SHUTDOWN_WAIT has passed.
  public void shutdown() {
    close();
    thread.shutdown();
    try {
      if (!thread.awaitTermination(SHUTDOWN_WAIT.toMillis(), TimeUnit.MILLISECONDS)) {
        Mcbi.LOGGER.warn("The journal was still saving when the game closed");
      }
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      Mcbi.LOGGER.warn("Waiting for the journal to save was interrupted");
    }
  }

  private void load(Path path) {
    lastSaveNanos = System.nanoTime();
    hasSaveFailed = false;
    if (Files.notExists(path)) {
      open = Optional.of(new OpenJournal(path, new Journal()));
      return;
    }
    final String text;
    try {
      text = Files.readString(path);
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not read the journal {}: {}", path, exception.toString());
      closedStatus = new JournalStatus.Unreadable(path);
      return;
    }
    switch (JournalFile.read(text)) {
      case JournalRead.Loaded loaded -> open = Optional.of(new OpenJournal(path, loaded.journal()));
      case JournalRead.TooNew tooNew -> {
        Mcbi.LOGGER.warn(
            "Not recording: the journal {} has schema version {}, newer than this mod's {}",
            path,
            tooNew.schemaVersion(),
            JournalFile.SCHEMA_VERSION);
        closedStatus = new JournalStatus.TooNew(path);
      }
      case JournalRead.Unreadable unreadable -> {
        Mcbi.LOGGER.warn("Not recording: the journal {} is invalid: {}", path, unreadable.reason());
        closedStatus = new JournalStatus.Unreadable(path);
      }
    }
  }

  private void closeOpenJournal() {
    save();
    open = Optional.empty();
    closedStatus = new JournalStatus.NotOpen();
  }

  private JournalStatus status() {
    if (open.isEmpty()) {
      return closedStatus;
    }
    return new JournalStatus.Recording(
        open.get().path(), open.get().journal().counts(), hasSaveFailed);
  }

  private void scheduleSave() {
    if (isSaveScheduled) {
      return;
    }
    isSaveScheduled = true;
    final long sinceLastSave = System.nanoTime() - lastSaveNanos;
    final long wait = Math.max(0, SAVE_INTERVAL.toNanos() - sinceLastSave);
    thread.schedule(
        () -> {
          isSaveScheduled = false;
          save();
        },
        wait,
        TimeUnit.NANOSECONDS);
  }

  private void save() {
    if (open.isEmpty() || !open.get().journal().hasUnsavedChanges()) {
      return;
    }
    final Path path = open.get().path();
    final Path temporary = path.resolveSibling(path.getFileName() + TEMPORARY_SUFFIX);
    lastSaveNanos = System.nanoTime();
    // Written beside the journal and moved over it, so a crash never leaves half a file.
    try {
      Files.createDirectories(path.getParent());
      Files.writeString(temporary, JournalFile.write(open.get().journal()));
      Files.move(
          temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      open.get().journal().markSaved();
      hasSaveFailed = false;
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not save the journal {}: {}", path, exception.toString());
      hasSaveFailed = true;
    }
  }

  private record OpenJournal(Path path, Journal journal) {}
}
