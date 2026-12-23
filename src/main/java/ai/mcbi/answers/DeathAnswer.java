package ai.mcbi.answers;

import ai.mcbi.IdNames;
import ai.mcbi.journal.Death;
import ai.mcbi.journal.Place;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class DeathAnswer {
  private DeathAnswer() {}

  // dropped is empty when the game does not tell what became of the items.
  public static List<ChatText> describeLastDeath(
      List<Death> deaths, Instant now, Optional<DroppedAt> dropped) {
    if (deaths.isEmpty()) {
      return List.of(new ChatText.Translated("mcbi.answers.death.none"));
    }
    // By time, since deaths from another computer are recorded when they arrive.
    final Death death =
        deaths.stream().sorted(Comparator.comparing(Death::time)).toList().getLast();
    final List<ChatText> lines = new ArrayList<>();
    lines.add(
        new ChatText.Translated(
            "mcbi.answers.death.place",
            Position.describe(death.place().x(), death.place().y(), death.place().z()),
            DimensionNames.name(death.place().dimension()),
            TimeAgo.describe(Duration.between(death.time(), now))));
    if (death.cause().isPresent()) {
      final String cause = IdNames.toTitleWords(death.cause().get()).toLowerCase(Locale.ROOT);
      lines.add(new ChatText.Translated("mcbi.answers.death.cause", new ChatText.Plain(cause)));
    }
    if (death.killer().isPresent()) {
      lines.add(
          new ChatText.Translated(
              "mcbi.answers.death.killer", GameNames.entity(death.killer().get())));
    }
    items(dropped, death.place()).ifPresent(lines::add);
    return lines;
  }

  // One line for a player who has just respawned.
  public static ChatText describeRespawn(Place death, Place player, Optional<DroppedAt> dropped) {
    final ChatText position = Position.describe(death.x(), death.y(), death.z());
    final ChatText dimension = DimensionNames.name(death.dimension());
    final ChatText died =
        death.dimension().equals(player.dimension())
            ? new ChatText.Translated(
                "mcbi.answers.died.here",
                position,
                dimension,
                GroundDistance.describeBlocks(
                    GroundDistance.measureBetween(player.x(), player.z(), death.x(), death.z())))
            : new ChatText.Translated("mcbi.answers.died.elsewhere", position, dimension);
    return items(dropped, death)
        .<ChatText>map(items -> new ChatText.Translated("mcbi.answers.sentences", died, items))
        .orElse(died);
  }

  // Empty when the items are those of another death.
  private static Optional<ChatText> items(Optional<DroppedAt> dropped, Place death) {
    return dropped.filter(at -> at.place().equals(death)).map(at -> at.items().describe());
  }
}
