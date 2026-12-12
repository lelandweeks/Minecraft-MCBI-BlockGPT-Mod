package ai.mcbi.ask;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Cuts the first paragraph from an answer's text, as the BlockGPT page reads paragraphs
 * (paragraphs() in apps/web/lib/oracle-answer.ts): lines up to a blank line or a list item, joined
 * with spaces, or a single list item when the answer opens with one.
 */
public final class FirstParagraph {
  private static final Pattern LIST_ITEM = Pattern.compile("^\\s*(?:[-*]|\\d+\\.)\\s+(.*)$");
  // Enough of a line still arriving to know it opens a list item.
  private static final Pattern LIST_ITEM_START = Pattern.compile("^\\s*(?:[-*]|\\d+\\.)\\s");

  private FirstParagraph() {}

  /** The first paragraph of an answer still arriving, once a later line shows it has ended. */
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

  /** The first paragraph of a whole answer; empty when the answer holds no text. */
  public static Optional<String> ofWhole(String text) {
    return firstBlock(Arrays.asList(text.split("\n"))).map(Block::text);
  }

  /** {@code isClosed} says a blank line or a list item followed the paragraph. */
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
