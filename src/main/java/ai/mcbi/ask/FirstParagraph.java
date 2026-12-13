package ai.mcbi.ask;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Cuts paragraphs as paragraphs() in apps/web/lib/oracle-answer.ts does.
public final class FirstParagraph {
  private static final Pattern LIST_ITEM = Pattern.compile("^\\s*(?:[-*]|\\d+\\.)\\s+(.*)$");
  // Matches a line that is still arriving as soon as it shows a list item.
  private static final Pattern LIST_ITEM_START = Pattern.compile("^\\s*(?:[-*]|\\d+\\.)\\s");

  private FirstParagraph() {}

  // Empty until a later line shows the first paragraph has ended.
  public static Optional<String> ofPartial(String text) {
    final List<String> lines = Arrays.asList(text.split("\n", -1));
    final String arriving = lines.getLast();
    final Optional<Block> block = firstBlock(lines.subList(0, lines.size() - 1));
    if (block.isEmpty()) {
      return Optional.empty();
    }
    final boolean hasEnded = block.get().isClosed() || LIST_ITEM_START.matcher(arriving).find();
    return hasEnded ? Optional.of(block.get().text()) : Optional.empty();
  }

  public static Optional<String> ofWhole(String text) {
    return firstBlock(Arrays.asList(text.split("\n"))).map(Block::text);
  }

  private record Block(String text, boolean isClosed) {}

  private static Optional<Block> firstBlock(List<String> lines) {
    int first = 0;
    while (first < lines.size() && lines.get(first).isBlank()) {
      first++;
    }
    if (first == lines.size()) {
      return Optional.empty();
    }
    final Matcher item = LIST_ITEM.matcher(lines.get(first));
    if (item.matches()) {
      return Optional.of(new Block(item.group(1).strip(), true));
    }
    final List<String> paragraph = new ArrayList<>();
    for (String line : lines.subList(first, lines.size())) {
      if (line.isBlank() || LIST_ITEM.matcher(line).matches()) {
        return Optional.of(new Block(String.join(" ", paragraph), true));
      }
      paragraph.add(line.strip());
    }
    return Optional.of(new Block(String.join(" ", paragraph), false));
  }
}
