package ai.mcbi.net;

import java.util.regex.Pattern;

public final class ExceptionText {
  // HttpClient quotes a malformed reply in its message, as in: Invalid status line: "...". The
  // reply can hold the account token or an answer.
  private static final Pattern QUOTED_REPLY = Pattern.compile("\".*", Pattern.DOTALL);

  private ExceptionText() {}

  // The exception's class and message, safe to log after a request to mcbi.ai.
  public static String describe(Throwable exception) {
    return QUOTED_REPLY.matcher(exception.toString()).replaceFirst("(reply left out)");
  }
}
