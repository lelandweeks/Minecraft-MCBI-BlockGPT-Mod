package ai.mcbi.yourworld;

import ai.mcbi.answers.ChatText;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Counts things by kind and shows the most common ones, with one line for the rest.
final class TopKinds {
  // Chosen: enough to say what a world is like without filling the screen.
  static final int SHOWN = 3;

  private TopKinds() {}

  // Ties go in the order the kinds are first met.
  static List<StatLine> describe(Collection<ChatText> kinds, String oneMoreKey, String moreKey) {
    final Map<ChatText, Long> countByKind = new LinkedHashMap<>();
    kinds.forEach(kind -> countByKind.merge(kind, 1L, Long::sum));
    final List<Map.Entry<ChatText, Long>> ordered = new ArrayList<>(countByKind.entrySet());
    ordered.sort(Map.Entry.comparingByValue(Comparator.reverseOrder()));
    final List<StatLine> lines = new ArrayList<>();
    for (Map.Entry<ChatText, Long> kind : ordered.subList(0, Math.min(SHOWN, ordered.size()))) {
      lines.add(new StatLine(kind.getKey(), ChatText.grouped(kind.getValue())));
    }
    if (ordered.size() > SHOWN) {
      final List<Map.Entry<ChatText, Long>> rest = ordered.subList(SHOWN, ordered.size());
      lines.add(
          new StatLine(
              ChatText.counted(rest.size(), oneMoreKey, moreKey),
              ChatText.grouped(rest.stream().mapToLong(Map.Entry::getValue).sum())));
    }
    return lines;
  }
}
