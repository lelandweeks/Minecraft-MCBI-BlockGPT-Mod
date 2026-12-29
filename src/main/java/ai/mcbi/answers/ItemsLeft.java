package ai.mcbi.answers;

import java.time.Duration;

// What became of the items a death dropped. The durations are those of the item that disappears
// first.
public sealed interface ItemsLeft {
  // The items are loaded and their timer runs.
  record Disappearing(Duration left) implements ItemsLeft {}

  // Their timer runs only while a player is close enough.
  record Waiting(Duration left) implements ItemsLeft {}

  // Picked up, burned or disappeared.
  record Gone() implements ItemsLeft {}

  default ChatText describe() {
    return switch (this) {
      case Disappearing disappearing ->
          new ChatText.Translated(
              "mcbi.answers.items.disappearing",
              ShortDuration.describeSeconds(disappearing.left()));
      case Waiting waiting ->
          new ChatText.Translated(
              "mcbi.answers.items.waiting", ShortDuration.describeSeconds(waiting.left()));
      case Gone gone -> new ChatText.Translated("mcbi.answers.items.gone");
    };
  }
}
