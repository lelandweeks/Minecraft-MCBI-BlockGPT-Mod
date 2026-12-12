package ai.mcbi.ask;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

// BlockGPT writes only **bold**, `code` and [n] citations; [JE] and [BE] are answer text.
public final class Markdown {
  // Code spans first, so a star or citation inside one stays as written.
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
