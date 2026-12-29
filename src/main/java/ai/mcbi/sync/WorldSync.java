package ai.mcbi.sync;

import ai.mcbi.Mcbi;
import ai.mcbi.journal.DeviceEvent;
import ai.mcbi.journal.EventLog;
import ai.mcbi.journal.JournalListener;
import ai.mcbi.journal.JournalStore;
import ai.mcbi.journal.LogOrigin;
import ai.mcbi.journal.WorldRecord;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;

// Keeps the open world's memory the same on mcbi.ai and here while the player allows it. Requests
// run on a thread of its own, one at a time, and files are read and written on the journal's.
// Failures are only logged; what did not arrive goes out with the next request.
public final class WorldSync implements JournalListener {
  private static final Duration SEND_INTERVAL = Duration.ofMinutes(1);

  // Chosen: after a refusal that says no time or a download that failed, long enough not to send or
  // fetch the same megabytes every minute.
  private static final Duration REFUSED_WAIT = Duration.ofMinutes(10);

  // mcbi.ai takes 4 MiB a request; half a MiB is left for the rest of the body.
  private static final long BATCH_MAX_BYTES = 3584 * 1024;

  // Chosen: a send mcbi.ai refuses as out of order goes out once more from the count it answers.
  private static final int MAX_TRIES = 2;

  // Chosen: enough for the last minute of play on a slow network, and short enough not to hold the
  // game open.
  private static final Duration SHUTDOWN_WAIT = Duration.ofSeconds(5);

  private final JournalStore store;
  private final SyncClient client;
  private final ScheduledThreadPoolExecutor thread;
  private final List<Runnable> listeners = new CopyOnWriteArrayList<>();
  // Written on the sync thread, read on any.
  private volatile SyncStatus status = SyncStatus.NO_WORLD;
  private volatile Optional<Path> syncedWorld = Optional.empty();

  // Everything below is read and written on the sync thread only.
  private Optional<OpenWorld> world = Optional.empty();
  private long batchMaxBytes = BATCH_MAX_BYTES;
  private long nextSendNanos = System.nanoTime();
  // No request of any kind before this, as mcbi.ai asked.
  private long blockedUntilNanos = System.nanoTime();

  public WorldSync(JournalStore store, SyncClient client) {
    this.store = store;
    this.client = client;
    this.thread =
        new ScheduledThreadPoolExecutor(
            1,
            task -> Thread.ofPlatform().name("mcbi-sync").daemon().unstarted(task),
            new ThreadPoolExecutor.DiscardPolicy());
    this.thread.setContinueExistingPeriodicTasksAfterShutdownPolicy(false);
  }

  public void register() {
    store.listen(this);
    thread.scheduleWithFixedDelay(
        () -> runLogged(this::syncWhenDue),
        SEND_INTERVAL.toNanos(),
        SEND_INTERVAL.toNanos(),
        TimeUnit.NANOSECONDS);
  }

  // The token to sync with, empty while the player is not linked or has the history off. Any
  // thread.
  public void allow(Optional<String> token) {
    final boolean isChanged = client.allow(token);
    onSyncThread(() -> {
      if (isChanged) {
        // A wait mcbi.ai asked of another link does not hold for this one.
        blockedUntilNanos = System.nanoTime();
      }
      syncWhenDue();
    });
  }

  // Any thread.
  public SyncStatus status() {
    return status;
  }

  // The journal folder of the open world while mcbi.ai and this computer hold the same of it, which
  // is never so for a world deleted from mcbi.ai. Any thread.
  public Optional<Path> syncedWorld() {
    return syncedWorld;
  }

  // listener runs on the sync thread after each change of status.
  public void listen(Runnable listener) {
    listeners.add(listener);
  }

  @Override
  public void opened(Path folder, WorldRecord record) {
    onSyncThread(() -> {
      world = Optional.of(new OpenWorld(folder, record));
      changeStatus(SyncStatus.WAITING);
      syncWhenDue();
    });
  }

  @Override
  public void closed() {
    onSyncThread(() -> {
      final Optional<OpenWorld> left = world;
      world = Optional.empty();
      changeStatus(SyncStatus.NO_WORLD);
      if (left.isPresent() && canRequest() && loadState(left.get())) {
        upload(left.get());
      }
    });
  }

  // reply runs on the sync thread, with whether mcbi.ai deleted the world. Any thread.
  public void deleteWorld(String linkedToken, Consumer<Boolean> reply) {
    onSyncThread(() -> {
      if (world.isEmpty()) {
        reply.accept(false);
        return;
      }
      final OpenWorld open = world.get();
      final boolean isDeleted = client.delete(open.record, linkedToken);
      if (isDeleted) {
        markDeleted(open, open.scope(linkedToken));
      }
      reply.accept(isDeleted);
    });
  }

  // Lets a deleted world sync again. Any thread.
  public void resumeWorld(String linkedToken) {
    onSyncThread(() -> {
      if (world.isPresent()) {
        final OpenWorld open = world.get();
        open.startDownloadOver();
        keep(open, SyncState.start(open.scope(linkedToken)));
        changeStatus(SyncStatus.WAITING);
        syncWhenDue();
      }
    });
  }

  // task runs on the sync thread, after the work already handed to it. Any thread.
  void run(Runnable task) {
    onSyncThread(task);
  }

  // After the last world was closed. Blocks until its last send is done, or SHUTDOWN_WAIT has
  // passed.
  public void shutdown() {
    // The journal thread hands over the closed world first.
    store.run(thread::shutdown);
    try {
      if (!thread.awaitTermination(SHUTDOWN_WAIT.toMillis(), TimeUnit.MILLISECONDS)) {
        Mcbi.LOGGER.warn("The world history was still being sent when the game closed");
      }
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      Mcbi.LOGGER.warn("Waiting for the world history to be sent was interrupted");
    }
  }

  private void syncWhenDue() {
    if (world.isEmpty() || !canRequest() || !loadState(world.get())) {
      return;
    }
    final OpenWorld open = world.get();
    if (!open.hasDownloaded && System.nanoTime() - open.nextDownloadNanos >= 0) {
      open.nextDownloadNanos = System.nanoTime() + REFUSED_WAIT.toNanos();
      download(open);
    }
    if (canRequest() && System.nanoTime() - nextSendNanos >= 0) {
      upload(open);
    }
  }

  private boolean canRequest() {
    return client.token().isPresent() && System.nanoTime() - blockedUntilNanos >= 0;
  }

  // False when the world was deleted from mcbi.ai.
  private boolean loadState(OpenWorld open) {
    final Optional<String> token = client.token();
    if (token.isEmpty()) {
      return false;
    }
    final SyncScope scope = open.scope(token.get());
    if (open.state.isEmpty() || !open.state.get().scope().equals(scope)) {
      open.state = Optional.of(onJournalThread(() -> SyncFile.read(open.folder, scope)));
      open.startDownloadOver();
    }
    if (open.state.get().isDeleted()) {
      showStatus(open, SyncStatus.DELETED);
      return false;
    }
    return true;
  }

  // Merges what other computers sent since the last download. With nothing known about what the
  // site holds, asks as no computer at all, so this computer's own events come too: they tell which
  // lines are still to be sent, and bring back any the log has lost.
  private void download(OpenWorld open) {
    final boolean isNew = open.state.orElseThrow().isNew();
    final String exceptDevice = isNew ? UUID.randomUUID().toString() : open.record.deviceId();
    Optional<String> cursor = open.state.orElseThrow().cursor();
    int ownOnSite = 0;
    int ownInLog = 0;
    while (true) {
      final Optional<MemoryAnswer.Page> page = fetchPage(open, exceptDevice, cursor);
      if (page.isEmpty()) {
        return;
      }
      final List<DeviceEvent> events = page.get().events();
      final Optional<Integer> held = onJournalThread(() -> store.merge(open.folder, events));
      if (held.isEmpty()) {
        return;
      }
      ownOnSite += countOwn(open, events);
      ownInLog += held.get();
      // The same cursor again would bring the same page.
      final boolean isLast = events.isEmpty() || cursor.equals(Optional.of(page.get().cursor()));
      cursor = Optional.of(page.get().cursor());
      final SyncState reached = open.state.orElseThrow().withCursor(page.get().cursor());
      if (isNew && isLast) {
        // Lines are sent in order, so the ones the site holds are the log's first.
        final long sentBytes = pending(open, 0).endAfter(ownInLog);
        final var progress = new SyncProgress(ownOnSite, ownOnSite, sentBytes);
        open.hasDownloaded = keep(open, reached.withProgress(progress));
        return;
      }
      if (!isNew && !keep(open, reached)) {
        return;
      }
      if (isLast) {
        open.hasDownloaded = true;
        return;
      }
    }
  }

  private static int countOwn(OpenWorld open, List<DeviceEvent> events) {
    final String device = open.record.deviceId();
    return (int) events.stream().filter(event -> event.deviceId().equals(device)).count();
  }

  // Empty when no page came, after acting on the answer.
  private Optional<MemoryAnswer.Page> fetchPage(
      OpenWorld open, String exceptDevice, Optional<String> cursor) {
    return switch (client.fetchMemory(open.record, exceptDevice, cursor)) {
      case MemoryAnswer.Page page -> Optional.of(page);
      case MemoryAnswer.UnknownWorld unknown -> {
        final SyncState state = open.state.orElseThrow();
        if (state.progress().confirmedEvent() > 0) {
          markDeleted(open, state.scope());
        } else {
          open.hasDownloaded = true;
        }
        yield Optional.empty();
      }
      case MemoryAnswer.RateLimited limited -> {
        block(limited.retryAfter());
        yield Optional.empty();
      }
      case MemoryAnswer.Failed failed -> Optional.empty();
    };
  }

  // Sends one batch, the oldest lines first.
  private void upload(OpenWorld open) {
    for (int tries = 0; tries < MAX_TRIES; tries++) {
      final SyncState state = open.state.orElseThrow();
      if (state.isDeleted() || (state.isNew() && !open.hasDownloaded)) {
        return;
      }
      final PendingLines pending = pending(open, state.progress().confirmedBytes());
      if (pending.batch().isEmpty()) {
        showUploaded(open, true);
        return;
      }
      final SyncState sending =
          state.withProgress(state.progress().withSent(pending.batch().size()));
      if (!keep(open, sending)) {
        return;
      }
      nextSendNanos = System.nanoTime() + SEND_INTERVAL.toNanos();
      final int fromEvent = state.progress().confirmedEvent();
      switch (client.send(open.record, fromEvent, pending.batch())) {
        case SendAnswer.Counted counted -> {
          // A refused request stored nothing, so only what earlier ones sent may be there.
          count(open, counted.isAccepted() ? sending : state, pending, counted.confirmedEvent());
          if (counted.isAccepted()) {
            showUploaded(open, pending.isWholeInBatch());
            return;
          }
        }
        case SendAnswer.TooLarge tooLarge -> {
          batchMaxBytes = Math.max(1, batchMaxBytes / 2);
          showUploaded(open, false);
          return;
        }
        case SendAnswer.RateLimited limited -> {
          block(limited.retryAfter());
          showUploaded(open, false);
          return;
        }
        case SendAnswer.Refused refused -> {
          block(Optional.empty());
          showUploaded(open, false);
          return;
        }
        case SendAnswer.Failed failed -> {
          showUploaded(open, false);
          return;
        }
      }
    }
  }

  private void count(OpenWorld open, SyncState state, PendingLines pending, int siteCount) {
    final SyncProgress progress = state.progress();
    if (siteCount == 0 && progress.confirmedEvent() > 0) {
      markDeleted(open, state.scope());
      return;
    }
    if (progress.explains(siteCount)) {
      keep(open, state.withProgress(progress.confirm(siteCount, pending)));
      return;
    }
    // As after a backup of the save was put back. The next download tells what the site holds.
    keep(open, SyncState.start(state.scope()));
    open.startDownloadOver();
    download(open);
  }

  private PendingLines pending(OpenWorld open, long start) {
    return onJournalThread(() -> {
      try {
        if (open.origin.isEmpty()) {
          final Path log = open.folder.resolve(JournalStore.EVENTS_FILE);
          open.origin = Optional.of(EventLog.findOrigin(log, open.record.deviceId()));
        }
        return PendingLines.read(open.folder, start, open.origin.get(), batchMaxBytes);
      } catch (IOException exception) {
        throw new UncheckedIOException(exception);
      }
    });
  }

  private void markDeleted(OpenWorld open, SyncScope scope) {
    keep(open, SyncState.deleted(scope));
    showStatus(open, SyncStatus.DELETED);
  }

  // False when the change could not be saved, so nothing that depends on it may be sent.
  private boolean keep(OpenWorld open, SyncState changed) {
    open.state = Optional.of(changed);
    return onJournalThread(() -> SyncFile.save(open.folder, changed));
  }

  private void block(Optional<Duration> retryAfter) {
    blockedUntilNanos = System.nanoTime() + retryAfter.orElse(REFUSED_WAIT).toNanos();
  }

  private void showUploaded(OpenWorld open, boolean isAllSent) {
    showStatus(open, isAllSent && open.hasDownloaded ? SyncStatus.SYNCED : SyncStatus.WAITING);
  }

  // A world the player has left no longer shows anywhere.
  private void showStatus(OpenWorld open, SyncStatus changed) {
    if (world.equals(Optional.of(open))) {
      changeStatus(changed);
    }
  }

  private void changeStatus(SyncStatus changed) {
    if (status != changed) {
      status = changed;
      syncedWorld =
          changed == SyncStatus.SYNCED ? world.map(open -> open.folder) : Optional.empty();
      listeners.forEach(Runnable::run);
    }
  }

  private <T> T onJournalThread(Supplier<T> task) {
    return store.ask(task).join();
  }

  private void onSyncThread(Runnable task) {
    thread.execute(() -> runLogged(task));
  }

  // The executor keeps a task's exception in a Future nothing reads, so it is logged here.
  private static void runLogged(Runnable task) {
    try {
      task.run();
    } catch (RuntimeException exception) {
      Mcbi.LOGGER.warn("Syncing the world history failed: {}", exception.toString());
    }
  }

  private static final class OpenWorld {
    private final Path folder;
    private final WorldRecord record;
    // Empty until the player first allows the sync.
    private Optional<SyncState> state = Optional.empty();
    private boolean hasDownloaded;
    // Read once a visit, on the journal thread: nothing recorded later changes it.
    private Optional<LogOrigin> origin = Optional.empty();
    private long nextDownloadNanos = System.nanoTime();

    private OpenWorld(Path folder, WorldRecord record) {
      this.folder = folder;
      this.record = record;
    }

    private void startDownloadOver() {
      hasDownloaded = false;
      nextDownloadNanos = System.nanoTime();
    }

    private SyncScope scope(String token) {
      return SyncScope.of(token, record.world().id(), record.deviceId());
    }
  }
}
