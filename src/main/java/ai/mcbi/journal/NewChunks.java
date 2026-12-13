package ai.mcbi.journal;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// The chunks the client has loaded this session, so each is recorded once however often it
// reloads, and those still waiting for a structure lookup. Not thread-safe.
public final class NewChunks {
  private final Set<ChunkPosition> loaded = new HashSet<>();
  private final Deque<ChunkPosition> awaitingStructures = new ArrayDeque<>();

  // True only the first time a chunk loads this session.
  public boolean markLoaded(ChunkPosition chunk) {
    return loaded.add(chunk);
  }

  public void awaitStructures(ChunkPosition chunk) {
    awaitingStructures.add(chunk);
  }

  // At most max chunks, in the order they loaded.
  public List<ChunkPosition> takeAwaitingStructures(int max) {
    final List<ChunkPosition> taken = new ArrayList<>();
    while (taken.size() < max && !awaitingStructures.isEmpty()) {
      taken.add(awaitingStructures.removeFirst());
    }
    return taken;
  }

  public void clear() {
    loaded.clear();
    awaitingStructures.clear();
  }
}
