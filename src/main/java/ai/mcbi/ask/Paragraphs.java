package ai.mcbi.ask;

import java.util.ArrayList;
import java.util.List;

// Cuts a whole answer as paragraphs() in apps/web/lib/oracle-answer.ts does. A list item is a
// paragraph of its own and keeps its marker, which chat does not draw another way.
public final class Paragraphs {
  private Paragraphs() {}

  public static List<String> split(String text) {
    final List<String> paragraphs = new ArrayList<>();
    final List<String> open = new ArrayList<>();
    for (String line : text.split("\n")) {
      final boolean isListItem = FirstParagraph.LIST_ITEM.matcher(line).matches();
      if (line.isBlank() || isListItem) {
        close(open, paragraphs);
      }
      if (isListItem) {
        paragraphs.add(line.strip());
      } else if (!line.isBlank()) {
        open.add(line.strip());
      }
    }
    close(open, paragraphs);
    return paragraphs;
  }

  private static void close(List<String> open, List<String> paragraphs) {
    if (!open.isEmpty()) {
      paragraphs.add(String.join(" ", open));
      open.clear();
    }
  }
}
