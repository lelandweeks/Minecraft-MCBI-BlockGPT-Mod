package ai.mcbi.answers;

import ai.mcbi.journal.Place;
import java.time.Duration;
import java.util.List;
import java.util.Locale;

// The time the items of one death have left, that of the item which disappears first. That item is
// at place.
public record ItemsTimer(Duration left, boolean isCounting, Place place) {
  // For the chat line and the answer about a death.
  public ItemsLeft itemsLeft() {
    return isCounting ? new ItemsLeft.Disappearing(left) : new ItemsLeft.Waiting(left);
  }

  // One text for each row in the corner of the screen.
  public List<ChatText> describe(String playerDimension) {
    final ChatText time =
        new ChatText.Plain(
            String.format(Locale.ROOT, "%d:%02d", left.toMinutes(), left.toSecondsPart()));
    if (isCounting) {
      return List.of(time);
    }
    final ChatText reason =
        place.dimension().equals(playerDimension)
            ? new ChatText.Translated("mcbi.items_timer.not_loaded")
            : new ChatText.Translated(
                "mcbi.items_timer.elsewhere", DimensionNames.name(place.dimension()));
    return List.of(new ChatText.Translated("mcbi.items_timer.paused", time), reason);
  }
}
