package ai.mcbi.answers;

import java.util.List;
import java.util.Optional;

// The first results of an answer, and a line for the rest.
public final class ShortList {
  // Chosen: five results can be read at a glance in chat.
  private static final int MAX_RESULTS = 5;

  private ShortList() {}

  public static <T> List<T> first(List<T> results) {
    return results.subList(0, Math.min(MAX_RESULTS, results.size()));
  }

  // Empty when first holds every result.
  public static Optional<ChatText> more(List<?> results) {
    if (results.size() <= MAX_RESULTS) {
      return Optional.empty();
    }
    return Optional.of(
        new ChatText.Translated(
            "mcbi.answers.more", new ChatText.Plain(results.size() - MAX_RESULTS)));
  }
}
