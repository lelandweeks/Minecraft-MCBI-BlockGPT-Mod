package ai.mcbi.journal;

import ai.mcbi.Mcbi;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;

// Owns the open journal on a thread of its own, so no file work runs on a game thread.
public final class JournalStore {
  public static final String EVENTS_FILE = "events.jsonl";
  public static final String STATE_FILE = "state.json";

  // Chosen: a crash loses at most this much of the event log.
  private static final Duration APPEND_INTERVAL = Duration.ofSeconds(5);

  // Chosen: state.json is rewritten whole, so less often than the log; the log covers the gap.
  private static final Duration STATE_INTERVAL = Duration.ofSeconds(30);

  // Chosen: enough to write a large journal to a slow disk while the game closes.
  private static final Duration SHUTDOWN_WAIT = Duration.ofSeconds(10);

  // Chosen: longer than reading a small file takes, and short enough not to hold up a sign-in.
  private static final Duration DEVICE_ID_WAIT = Duration.ofSeconds(5);

  // Chosen: longer than reading a large journal takes as a world opens, and short enough not to
  // hold up a question.
  private static final Duration ENDER_CHEST_WAIT = Duration.ofSeconds(5);

  private static final byte LINE_BREAK = '\n';

  private final ItemVersions items;
  private final WorldIds worldIds;
  private final List<JournalListener> listeners = new ArrayList<>();
  private final ScheduledThreadPoolExecutor thread;
  // Written on the journal thread, read on the client thread.
  private volatile Optional<Path> openFolder = Optional.empty();
  // Written on the journal thread, read on the client thread.
  private volatile List<List<Place>> containerPlaces = List.of();
  // Written on the journal thread, read on the client thread.
  private volatile Map<String, LastPlace> villagerPlaces = Map.of();
  // Written on the journal thread, read on any.
  private volatile Optional<String> knownDeviceId = Optional.empty();

  // Everything below is read and written on the journal thread only.
  private Optional<OpenJournal> open = Optional.empty();
  private JournalStatus closedStatus = new JournalStatus.NotOpen();
  private final List<UnwrittenEvent> unwritten = new ArrayList<>();
  // Lines in events.jsonl, and how many of them state.json on disk reflects.
  private int eventCount;
  private int stateEventCount;
  private boolean isWriteScheduled;
  private boolean hasSaveFailed;
  private long lastStateNanos = System.nanoTime();

  public JournalStore(ItemVersions items, WorldIds worldIds) {
    this.items = items;
    this.worldIds = worldIds;
    // Work handed over after shutdown is dropped: the game is closing and the last save has run.
    this.thread =
        new ScheduledThreadPoolExecutor(
            1,
            task -> Thread.ofPlatform().name("mcbi-journal").daemon().unstarted(task),
            new ThreadPoolExecutor.DiscardPolicy());
    this.thread.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);
  }

  // This computer's id, at once when a journal has been open since the game started. Empty when it
  // could not be read or saved, or the journal thread is busy for too long.
  public CompletableFuture<Optional<String>> deviceId() {
    if (knownDeviceId.isPresent()) {
      return CompletableFuture.completedFuture(knownDeviceId);
    }
    final var id = new CompletableFuture<Optional<String>>();
    onJournalThread(() -> id.complete(readDeviceId()));
    return id.completeOnTimeout(Optional.empty(), DEVICE_ID_WAIT.toMillis(), TimeUnit.MILLISECONDS);
  }

  private Optional<String> readDeviceId() {
    knownDeviceId = worldIds.deviceId();
    return knownDeviceId;
  }

  // Called before the first world opens.
  public void listen(JournalListener listener) {
    listeners.add(listener);
  }

  public void open(WorldToOpen world) {
    onJournalThread(() -> {
      closeOpenJournal();
      load(world.journalFolder());
      if (open.isPresent()) {
        final Optional<WorldRecord> record = recordWorld(world);
        recordUnsentEnderChest();
        // The sync reads the log at once, and the record says whose the lines before it are.
        write();
        record.ifPresent(opened ->
            listeners.forEach(listener -> listener.opened(world.journalFolder(), opened)));
      }
    });
  }

  // Writes the first line of a journal that does not exist yet, and leaves the open one open. reply
  // runs on the journal thread, with false when the journal could not be written.
  public void create(WorldToOpen world, Consumer<Boolean> reply) {
    onJournalThread(() -> reply.accept(hasCreated(world)));
  }

  public void close() {
    onJournalThread(this::closeOpenJournal);
  }

  // Ignored while no journal is open.
  public void record(JournalEvent event) {
    onJournalThread(() -> recordNow(event));
  }

  // For a container on a shared world: ignored until the player has placed it or put an item into
  // it.
  public void recordIfPlayers(ContainerContents contents) {
    onJournalThread(() -> {
      if (open.isPresent() && open.get().journal().hasPlayerSign(contents.places())) {
        recordNow(contents);
      }
    });
  }

  // Ignored unless the journal in folder is the one open.
  public void recordIn(Path folder, JournalEvent event) {
    onJournalThread(() -> {
      if (isOpen(folder)) {
        recordNow(event);
      }
    });
  }

  // task runs on the journal thread, after the work already handed to it.
  public <T> CompletableFuture<T> ask(Supplier<T> task) {
    return CompletableFuture.supplyAsync(task, thread);
  }

  // Adds downloaded events of the world in folder, leaving out what the log already holds. Returns
  // how many of them are lines this computer wrote to the log itself, or empty when that journal is
  // not open or the log could not be written. Journal thread only.
  public Optional<Integer> merge(Path folder, List<DeviceEvent> events) {
    if (!isOpen(folder)) {
      return Optional.empty();
    }
    write();
    int ownLines = 0;
    try {
      final HeldEvents held = findHeld(folder, new HashSet<>(events));
      for (DeviceEvent event : events) {
        if (held.own().contains(event)) {
          ownLines++;
        } else if (held.merged().add(event) && open.get().journal().apply(event.event())) {
          unwritten.add(new UnwrittenEvent(event.event(), Optional.of(event.deviceId())));
        }
      }
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not read the journal {}: {}", folder, exception.toString());
      return Optional.empty();
    }
    villagerPlaces = open.get().journal().lastPlaces();
    write();
    scheduleWrite();
    return unwritten.isEmpty() ? Optional.of(ownLines) : Optional.empty();
  }

  // Every session in the open journal's log, which alone holds them. Empty when the log could not
  // be read or holds no session of this computer. Journal thread only, while a journal is open.
  public Optional<PlayedSessions> sessions() {
    write();
    final OpenJournal journal = open.orElseThrow();
    final String thisDevice = journal.journal().world().map(WorldRecord::deviceId).orElse("");
    // A copy of a world keeps the computers its lines came with, so each session stays whole.
    final var origin = new LogOrigin(thisDevice, thisDevice, 0, "");
    final var reader = new SessionReader();
    try {
      EventLog.read(journal.folder().resolve(EVENTS_FILE), 0, origin, reader::accept);
    } catch (IOException | JsonParseException exception) {
      Mcbi.LOGGER.warn("Could not read the journal {}: {}", journal.folder(), exception.toString());
      return Optional.empty();
    }
    return reader.sessions(thisDevice);
  }

  // The open journal's folder.
  public Optional<Path> openFolder() {
    return openFolder;
  }

  // As Journal.containerPlaces for the open journal, empty while none is open.
  public List<List<Place>> containerPlaces() {
    return containerPlaces;
  }

  // As Journal.lastPlaces for the open journal, empty while none is open.
  public Map<String, LastPlace> villagerPlaces() {
    return villagerPlaces;
  }

  // The open journal's record of the ender chest. Empty when there is none, or when the journal
  // thread is busy for too long.
  public CompletableFuture<Optional<EnderChestContents>> enderChest() {
    return ask(() -> open.flatMap(journal -> journal.journal().enderChest()))
        .completeOnTimeout(Optional.empty(), ENDER_CHEST_WAIT.toMillis(), TimeUnit.MILLISECONDS);
  }

  // The reply runs on the journal thread.
  public void status(Consumer<JournalStatus> reply) {
    onJournalThread(() -> reply.accept(status()));
  }

  // Both replies run on the journal thread, which alone may touch the journal.
  public void read(Consumer<OpenJournal> whenOpen, Consumer<JournalStatus> whenClosed) {
    onJournalThread(() -> {
      if (open.isPresent()) {
        whenOpen.accept(open.get());
      } else {
        whenClosed.accept(closedStatus);
      }
    });
  }

  // task runs on the journal thread, after the work already handed to it.
  public void run(Runnable task) {
    onJournalThread(task);
  }

  // After the last world was closed. Blocks until the last save is written, or SHUTDOWN_WAIT has
  // passed.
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

  // The executor keeps a task's exception in a Future nothing reads, so it is logged here.
  private void onJournalThread(Runnable task) {
    thread.execute(() -> runLogged(task));
  }

  // Keep the line to the exception alone: replies passed in by callers build chat answers.
  private static void runLogged(Runnable task) {
    try {
      task.run();
    } catch (RuntimeException exception) {
      Mcbi.LOGGER.warn("A journal task failed", exception);
    }
  }

  private boolean isOpen(Path folder) {
    return open.isPresent() && open.get().folder().equals(folder);
  }

  private void recordNow(JournalEvent event) {
    if (open.isEmpty() || !open.get().journal().apply(event)) {
      return;
    }
    unwritten.add(new UnwrittenEvent(event, Optional.empty()));
    if (event instanceof ContainerContents
        || event instanceof ContainerGone
        || event instanceof ContainerPlaced
        || event instanceof ContainerFilled) {
      containerPlaces = open.get().journal().containerPlaces();
    }
    if (event instanceof VillagerTrades || event instanceof VillagerSighting) {
      villagerPlaces = open.get().journal().lastPlaces();
    }
    scheduleWrite();
  }

  private boolean hasCreated(WorldToOpen world) {
    final Optional<WorldRecord> record = worldRecord(world);
    if (record.isEmpty()) {
      return false;
    }
    final Path folder = world.journalFolder();
    try {
      Files.createDirectories(folder.getParent());
      Files.createDirectory(folder);
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not create the journal {}: {}", folder, exception.toString());
      return false;
    }
    final Path log = folder.resolve(EVENTS_FILE);
    try {
      Files.writeString(
          log, JournalFile.eventLine(record.get(), items.current()) + (char) LINE_BREAK);
      return true;
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not create the journal {}: {}", folder, exception.toString());
      deleteUnfinished(log);
      deleteUnfinished(folder);
      return false;
    }
  }

  // A folder left behind would be the one opened next time.
  private static void deleteUnfinished(Path path) {
    try {
      Files.deleteIfExists(path);
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not delete {}: {}", path, exception.toString());
    }
  }

  // Runs before any other event of the visit, so the world's record comes before every line this
  // computer writes. Empty when the world could not be given an id.
  private Optional<WorldRecord> recordWorld(WorldToOpen world) {
    final Optional<WorldRecord> record = worldRecord(world);
    record.ifPresent(this::recordNow);
    return record;
  }

  private Optional<WorldRecord> worldRecord(WorldToOpen world) {
    final Optional<String> deviceId = readDeviceId();
    final Optional<String> worldId = worldIds.worldId(world.source());
    if (deviceId.isEmpty() || worldId.isEmpty()) {
      return Optional.empty();
    }
    final WorldInfo info =
        new WorldInfo(
            worldId.get(), kind(world.source()), world.name(), world.gameVersion(), seed(world));
    return Optional.of(new WorldRecord(Instant.now(), deviceId.get(), info));
  }

  // The sync does not count ender chest lines from 0.2.0, so the latest one is added to the end of
  // the log again, where it is sent like any new line.
  private void recordUnsentEnderChest() {
    open.orElseThrow()
        .journal()
        .enderChest()
        .filter(contents -> contents.sentItems().isEmpty())
        .ifPresent(contents ->
            recordNow(
                EnderChestContents.recorded(contents.time(), contents.gameItems().orElseThrow())));
  }

  private static WorldKind kind(WorldSource source) {
    return switch (source) {
      case WorldSource.Save save -> WorldKind.SINGLE_PLAYER;
      case WorldSource.Server server -> WorldKind.SERVER;
      case WorldSource.Realm realm -> WorldKind.REALM;
    };
  }

  private static Optional<Long> seed(WorldToOpen world) {
    return world.source() instanceof WorldSource.Save save
        ? Optional.of(save.seed())
        : Optional.empty();
  }

  // Which of wanted the open journal already holds. A save moved here from another computer brings
  // that computer's lines with it, and a download can repeat.
  private HeldEvents findHeld(Path folder, Set<DeviceEvent> wanted) throws IOException {
    final var held = new HeldEvents(new HashSet<>(), new HashSet<>());
    final String thisDevice = open.orElseThrow().journal().world().orElseThrow().deviceId();
    final Path log = folder.resolve(EVENTS_FILE);
    EventLog.read(
        log,
        0,
        EventLog.findOrigin(log, thisDevice),
        line -> {
          final Optional<JsonObject> synced = JournalFile.syncedLine(line.json());
          if (synced.isEmpty()) {
            return;
          }
          final var event = new DeviceEvent(line.deviceId(), JournalFile.readSynced(synced.get()));
          if (wanted.contains(event)) {
            final boolean isOwn = line.deviceId().equals(thisDevice) && !line.isMerged();
            (isOwn ? held.own() : held.merged()).add(event);
          }
        });
    for (UnwrittenEvent event : unwritten) {
      event
          .deviceId()
          .ifPresent(device -> held.merged().add(new DeviceEvent(device, event.event())));
    }
    return held;
  }

  private void load(Path folder) {
    hasSaveFailed = false;
    lastStateNanos = System.nanoTime();
    final List<String> lines;
    final Optional<String> state;
    try {
      lines = readEvents(folder.resolve(EVENTS_FILE));
      final Path statePath = folder.resolve(STATE_FILE);
      state = Files.exists(statePath) ? Optional.of(Files.readString(statePath)) : Optional.empty();
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not read the journal {}: {}", folder, exception.toString());
      closedStatus = new JournalStatus.Unreadable(folder);
      return;
    }
    switch (JournalFile.read(state, lines, items)) {
      case JournalRead.Loaded loaded -> {
        open = Optional.of(new OpenJournal(folder, loaded.journal()));
        openFolder = Optional.of(folder);
        containerPlaces = loaded.journal().containerPlaces();
        villagerPlaces = loaded.journal().lastPlaces();
        eventCount = lines.size();
        stateEventCount = loaded.eventCount();
        if (stateEventCount != eventCount) {
          scheduleWrite();
        }
      }
      case JournalRead.TooNew tooNew -> {
        Mcbi.LOGGER.warn(
            "Not recording: the journal {} has schema version {}, newer than this mod's {}",
            folder,
            tooNew.schemaVersion(),
            JournalFile.SCHEMA_VERSION);
        closedStatus = new JournalStatus.TooNew(folder);
      }
      case JournalRead.Unreadable unreadable -> {
        Mcbi.LOGGER.warn(
            "Not recording: the journal {} is invalid: {}", folder, unreadable.reason());
        closedStatus = new JournalStatus.Unreadable(folder);
      }
    }
  }

  // A last line without a line break was cut off by a crash mid-write, so it is cut from the file.
  private static List<String> readEvents(Path path) throws IOException {
    if (Files.notExists(path)) {
      return List.of();
    }
    final byte[] bytes = Files.readAllBytes(path);
    int end = bytes.length;
    while (end > 0 && bytes[end - 1] != LINE_BREAK) {
      end--;
    }
    if (end < bytes.length) {
      Mcbi.LOGGER.warn("Dropping an unfinished last line from {}", path);
      try (FileChannel file = FileChannel.open(path, StandardOpenOption.WRITE)) {
        file.truncate(end);
      }
    }
    final String text = new String(Arrays.copyOf(bytes, end), StandardCharsets.UTF_8);
    return text.isEmpty() ? List.of() : text.lines().toList();
  }

  // Events that still fail to write are dropped, so they never reach the next journal opened.
  private void closeOpenJournal() {
    write();
    writeState();
    if (!unwritten.isEmpty()) {
      Mcbi.LOGGER.warn(
          "Dropping {} journal events that could not be saved to {}",
          unwritten.size(),
          open.orElseThrow().folder());
      unwritten.clear();
    }
    if (open.isPresent()) {
      listeners.forEach(JournalListener::closed);
    }
    open = Optional.empty();
    openFolder = Optional.empty();
    containerPlaces = List.of();
    villagerPlaces = Map.of();
    closedStatus = new JournalStatus.NotOpen();
  }

  private JournalStatus status() {
    if (open.isEmpty()) {
      return closedStatus;
    }
    return new JournalStatus.Recording(
        open.get().folder(), open.get().journal().counts(), hasSaveFailed);
  }

  private void scheduleWrite() {
    if (isWriteScheduled) {
      return;
    }
    isWriteScheduled = true;
    thread.schedule(
        () ->
            runLogged(() -> {
              isWriteScheduled = false;
              write();
              if (System.nanoTime() - lastStateNanos >= STATE_INTERVAL.toNanos()) {
                writeState();
              }
              if (!unwritten.isEmpty() || stateEventCount != eventCount) {
                scheduleWrite();
              }
            }),
        APPEND_INTERVAL.toNanos(),
        TimeUnit.NANOSECONDS);
  }

  // Appends the events not yet in events.jsonl. On failure they are kept for the next write.
  private void write() {
    if (open.isEmpty() || unwritten.isEmpty()) {
      return;
    }
    final var lines = new StringBuilder();
    for (UnwrittenEvent event : unwritten) {
      lines.append(event.line(items.current())).append((char) LINE_BREAK);
    }
    final Path path = open.get().folder().resolve(EVENTS_FILE);
    try {
      Files.createDirectories(path.getParent());
      Files.writeString(path, lines, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
      eventCount += unwritten.size();
      unwritten.clear();
      hasSaveFailed = false;
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not save the journal {}: {}", path, exception.toString());
      hasSaveFailed = true;
    }
  }

  // Waits while events are unwritten, since the state must reflect exactly the first eventCount
  // lines.
  private void writeState() {
    if (open.isEmpty() || !unwritten.isEmpty() || stateEventCount == eventCount) {
      return;
    }
    lastStateNanos = System.nanoTime();
    final Path path = open.get().folder().resolve(STATE_FILE);
    try {
      Files.createDirectories(path.getParent());
      ReplacedFile.write(
          path, JournalFile.state(open.get().journal(), eventCount, items.current()));
      stateEventCount = eventCount;
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not save the journal {}: {}", path, exception.toString());
      hasSaveFailed = true;
    }
  }

  // deviceId is empty for an event this computer recorded.
  private record UnwrittenEvent(JournalEvent event, Optional<String> deviceId) {
    String line(int dataVersion) {
      return deviceId
          .map(device -> JournalFile.mergedLine(new DeviceEvent(device, event), dataVersion))
          .orElseGet(() -> JournalFile.eventLine(event, dataVersion));
    }
  }

  // own holds events this computer wrote to the log itself, merged every other.
  private record HeldEvents(Set<DeviceEvent> own, Set<DeviceEvent> merged) {}
}
