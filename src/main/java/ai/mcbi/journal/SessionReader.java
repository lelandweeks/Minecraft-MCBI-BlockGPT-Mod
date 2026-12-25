package ai.mcbi.journal;

import com.google.gson.JsonObject;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

// Finds the sessions in a world's log, as docs/journal-format.md describes them. Takes its lines in
// order.
final class SessionReader {
  // The first two can be written between a crash and the next session_start. A star is no part of
  // what the player did in the world.
  private static final Set<String> OUTSIDE_SESSIONS =
      Set.of(JournalFile.WORLD, JournalFile.ENDER_CHEST_SEEN, JournalFile.PORTAL_STAR);

  private final List<Session> sessions = new ArrayList<>();
  private final Map<Recorder, Session> latestByRecorder = new HashMap<>();
  private final Map<StructureKey, StructureSighting> seenStructures = new HashMap<>();

  private Instant earliest = Instant.MAX;

  void accept(LoggedLine logged) {
    final JsonObject line = logged.json();
    final Instant time = JournalFile.instant(line, "time");
    if (time.isBefore(earliest)) {
      earliest = time;
    }
    final String type = JournalFile.string(line, "type");
    if (OUTSIDE_SESSIONS.contains(type)) {
      return;
    }
    final var recorder = new Recorder(logged.deviceId(), logged.isMerged());
    if (type.equals(JournalFile.SESSION_START)) {
      final var started = new Session(logged.deviceId(), time);
      sessions.add(started);
      latestByRecorder.put(recorder, started);
    }
    final Optional<StructureSighting> firstSeen =
        type.equals(JournalFile.STRUCTURE_SEEN) ? firstSighting(line) : Optional.empty();
    final Session session = latestByRecorder.get(recorder);
    // None before the first session_start, in a log from before sessions were recorded.
    if (session == null || session.isOver) {
      return;
    }
    session.end = time;
    firstSeen
        .filter(
            structure -> locatedBefore(session).noneMatch(located -> located.isSameAs(structure)))
        .ifPresent(session.structures::add);
    switch (type) {
      case JournalFile.CHUNK_LOADED -> session.newChunks++;
      case JournalFile.STRUCTURE_LOCATED -> {
        final var located = (LocatedStructure) JournalFile.readSynced(line);
        if (seenStructures.values().stream().noneMatch(located::isSameAs)
            && locatedBefore(session).noneMatch(other -> isSamePosition(other, located))) {
          session.locatedStructures.add(located);
        }
      }
      case JournalFile.DEATH -> session.deaths++;
      case JournalFile.PORTAL_TRIP -> session.portalTrips++;
      case JournalFile.SESSION_END -> {
        session.pausedSeconds = ((SessionEnd) JournalFile.readSynced(line)).pausedSeconds();
        session.isOver = true;
      }
      default -> {}
    }
  }

  // Empty when the log holds no session of thisDevice, whose latest one is the one being played.
  Optional<PlayedSessions> sessions(String thisDevice) {
    final Session current = latestByRecorder.get(new Recorder(thisDevice, false));
    if (current == null) {
      return Optional.empty();
    }
    final List<PlayedSession> others =
        sessions.stream().filter(session -> session != current).map(Session::toRecord).toList();
    return Optional.of(new PlayedSessions(current.toRecord(), others, earliest));
  }

  // An End City is written again once it is known whether it has a ship.
  private Optional<StructureSighting> firstSighting(JsonObject line) {
    final var sighting = (StructureSighting) JournalFile.readSynced(line);
    return seenStructures.putIfAbsent(StructureKey.of(sighting), sighting) == null
        ? Optional.of(sighting)
        : Optional.empty();
  }

  // What the other sessions found with /locate or a map.
  private Stream<LocatedStructure> locatedBefore(Session session) {
    return sessions.stream()
        .filter(other -> other != session)
        .flatMap(other -> other.locatedStructures.stream());
  }

  // /locate names one structure by its id or by any tag it is in.
  private static boolean isSamePosition(LocatedStructure one, LocatedStructure other) {
    return one.dimension().equals(other.dimension())
        && one.x() == other.x()
        && one.z() == other.z();
  }

  // This computer's own lines come back from mcbi.ai as merged ones when an older copy of the log
  // was put back. Those belong to earlier sessions than the one being played.
  private record Recorder(String deviceId, boolean isMerged) {}

  private static final class Session {
    private final String deviceId;
    private final Instant start;
    private final List<StructureSighting> structures = new ArrayList<>();
    private final List<LocatedStructure> locatedStructures = new ArrayList<>();
    private Instant end;
    private int pausedSeconds;
    private boolean isOver;
    private int newChunks;
    private int deaths;
    private int portalTrips;

    private Session(String deviceId, Instant start) {
      this.deviceId = deviceId;
      this.start = start;
      this.end = start;
    }

    private PlayedSession toRecord() {
      return new PlayedSession(
          deviceId,
          start,
          end,
          pausedSeconds,
          newChunks,
          structures,
          locatedStructures,
          deaths,
          portalTrips);
    }
  }
}
