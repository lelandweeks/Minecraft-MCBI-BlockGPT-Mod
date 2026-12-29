package ai.mcbi.journal;

import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Tells which villagers are not at their last place although the player is there. Not thread-safe.
public final class MissingVillagers {
  // Chosen: a server can send villagers only from close by, and needs a moment to send them.
  public static final int NEAR_DISTANCE = 16;
  private static final Duration WAIT = Duration.ofSeconds(5);

  // Since when, as System.nanoTime, each villager has been missing without a break.
  private final Map<String, Long> missingSince = new HashMap<>();

  public void clear() {
    missingSince.clear();
  }

  // missing holds the villagers not loaded now although the player is near their last place and its
  // chunks are loaded. Returns those missing for long enough, once each.
  public List<String> take(Set<String> missing, long nowNanos) {
    missingSince.keySet().retainAll(missing);
    missing.forEach(villagerId -> missingSince.putIfAbsent(villagerId, nowNanos));
    final Set<String> gone = new HashSet<>();
    missingSince.forEach((villagerId, since) -> {
      if (nowNanos - since >= WAIT.toNanos()) {
        gone.add(villagerId);
      }
    });
    missingSince.keySet().removeAll(gone);
    return List.copyOf(gone);
  }
}
