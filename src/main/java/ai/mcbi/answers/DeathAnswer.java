package ai.mcbi.answers;

import ai.mcbi.IdNames;
import ai.mcbi.journal.Death;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class DeathAnswer {
  private DeathAnswer() {}

  public static List<ChatText> describeLastDeath(List<Death> deaths, Instant now) {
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
          new ChatText.Translated("mcbi.answers.death.killer", entityName(death.killer().get())));
    }
    return lines;
  }

  // The game's own name for an entity type, keyed as EntityType.getDescriptionId builds it.
  private static ChatText entityName(String entityTypeId) {
    final String key = "entity." + entityTypeId.replace(':', '.').replace('/', '.');
    return new ChatText.GameName(key, IdNames.toTitleWords(entityTypeId));
  }
}
