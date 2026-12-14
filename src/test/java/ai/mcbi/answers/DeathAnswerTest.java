package ai.mcbi.answers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ai.mcbi.journal.Death;
import ai.mcbi.journal.Place;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class DeathAnswerTest {
  private static final Instant NOW = Instant.parse("2026-12-13T12:00:00Z");

  @Test
  void ofSeveralDeathsTheLastRecordedIsShownWithItsCauseAndKiller() {
    final Death older =
        new Death(
            Instant.parse("2026-12-13T09:00:00Z"),
            new Place("minecraft:overworld", 1, 2, 3),
            Optional.of("minecraft:fall"),
            Optional.empty());
    final Death latest =
        new Death(
            Instant.parse("2026-12-13T11:00:00Z"),
            new Place("minecraft:the_nether", -4, 70, 8),
            Optional.of("minecraft:mob_attack"),
            Optional.of("minecraft:wither_skeleton"));

    assertEquals(
        List.of(
            new ChatText.Translated(
                "mcbi.answers.death.place",
                new ChatText.Plain(-4),
                new ChatText.Plain(70),
                new ChatText.Plain(8),
                new ChatText.Translated("mcbi.dimension.the_nether"),
                new ChatText.Translated("mcbi.time.hour")),
            new ChatText.Translated("mcbi.answers.death.cause", new ChatText.Plain("mob attack")),
            new ChatText.Translated(
                "mcbi.answers.death.killer",
                new ChatText.GameName("entity.minecraft.wither_skeleton", "Wither Skeleton"))),
        DeathAnswer.describeLastDeath(List.of(older, latest), NOW));
  }

  @Test
  void aDeathOnAServerHasOnlyItsPlace() {
    final Death death =
        new Death(
            Instant.parse("2026-12-10T12:00:00Z"),
            new Place("minecraft:overworld", 1, 2, 3),
            Optional.empty(),
            Optional.empty());

    assertEquals(1, DeathAnswer.describeLastDeath(List.of(death), NOW).size());
  }

  @Test
  void noDeathsSaysSo() {
    assertEquals(
        List.of(new ChatText.Translated("mcbi.answers.death.none")),
        DeathAnswer.describeLastDeath(List.of(), NOW));
  }
}
