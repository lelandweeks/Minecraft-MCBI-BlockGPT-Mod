package ai.mcbi.ask;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Takes BlockGPT's markup out of a paragraph. The model writes only **bold**, `code` and [n]
 * citations (answerBlocks in apps/web/lib/oracle-answer.ts); any other bracket, such as [JE] or
 * [BE], is text.
 */
public final class Markdown {
  // A code span first, so a citation or a star inside it is left alone.
  private static final Pattern MARKUP =
      Pattern.compile("`([^`\\n]+)`|\\*\\*([^*]+)\\*\\*|[ \\t]*(?:\\[\\d+])+");
  private static final Pattern CITATIONS = Pattern.compile("[ \\t]*(?:\\[\\d+])+");

  private Markdown() {}

  public static String toPlainText(String text) {
    final Matcher matcher = MARKUP.matcher(text);
    final var plain = new StringBuilder();
    while (matcher.find()) {
      matcher.appendReplacement(plain, Matcher.quoteReplacement(replacement(matcher)));
    }
    matcher.appendTail(plain);
    return plain.toString().strip();
  }

  private static String replacement(Matcher matcher) {
    if (matcher.group(1) != null) {
      return matcher.group(1);
    }
    if (matcher.group(2) != null) {
      return CITATIONS.matcher(matcher.group(2)).replaceAll("");
    }
    return "";
  }
}
