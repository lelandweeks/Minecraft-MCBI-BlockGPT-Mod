package ai.mcbi.journal;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Tells whether the player put an item into an open container, from how many of each item the
// container and the player hold on every tick. An item counts as moved when one side gains it on
// the tick the other loses it, so what hoppers and other players add does not count. Not
// thread-safe.
public final class PutDetector {
  // Chosen: 2 seconds of 20 ticks, longer than the lag of a playable server. A server that refuses
  // a click moves the items back within its lag.
  private static final int SETTLE_TICKS = 40;

  // Empty until the first tick.
  private Map<String, Integer> container = Map.of();
  private Map<String, Integer> player = Map.of();
  private int ticks;
  // How many of each item the player put in and did not take back.
  private final Map<String, Integer> moved = new HashMap<>();
  private int ticksKept;
  private boolean hasKeptPut;
  // What the player took in the last SETTLE_TICKS, beyond what they had put in. Its return may be
  // the server refusing the take.
  private final List<Take> recentTakes = new ArrayList<>();

  // Both map each kind of item to its count. True once an item the player put in has stayed.
  public boolean look(Map<String, Integer> inContainer, Map<String, Integer> onPlayer) {
    recentTakes.removeIf(take -> ticks - take.tick() >= SETTLE_TICKS);
    if (ticks > 0) {
      final Set<String> items = new HashSet<>(player.keySet());
      items.addAll(onPlayer.keySet());
      items.forEach(item -> countMove(item, inContainer, onPlayer));
    }
    ticks++;
    container = Map.copyOf(inContainer);
    player = Map.copyOf(onPlayer);
    ticksKept = moved.isEmpty() ? 0 : ticksKept + 1;
    hasKeptPut |= ticksKept >= SETTLE_TICKS;
    return hasKeptPut;
  }

  // When the container closes: whether anything the player put in stayed, or is still there.
  public boolean hasPut() {
    return hasKeptPut || !moved.isEmpty();
  }

  private void countMove(
      String item, Map<String, Integer> inContainer, Map<String, Integer> onPlayer) {
    final int gained = inContainer.getOrDefault(item, 0) - container.getOrDefault(item, 0);
    final int lost = player.getOrDefault(item, 0) - onPlayer.getOrDefault(item, 0);
    if (gained > 0 && lost > 0) {
      final int put = Math.min(gained, lost) - giveBack(item, Math.min(gained, lost));
      if (put > 0) {
        moved.merge(item, put, Integer::sum);
      }
    }
    if (gained < 0 && lost < 0) {
      final int taken = Math.min(-gained, -lost);
      final int left = moved.getOrDefault(item, 0) - taken;
      moved.remove(item);
      if (left > 0) {
        moved.put(item, left);
      }
      if (left < 0) {
        recentTakes.add(new Take(item, -left, ticks));
      }
    }
  }

  // How many of count only undo recent takes, which then no longer count as recent.
  private int giveBack(String item, int count) {
    int undone = 0;
    for (int i = 0; i < recentTakes.size() && undone < count; i++) {
      final Take take = recentTakes.get(i);
      if (take.item().equals(item)) {
        final int back = Math.min(take.count(), count - undone);
        recentTakes.set(i, new Take(item, take.count() - back, take.tick()));
        undone += back;
      }
    }
    return undone;
  }

  private record Take(String item, int count, int tick) {}
}
