package ai.mcbi.answers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ai.mcbi.journal.Death;
import ai.mcbi.journal.Place;
import java.time.Duration;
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
                Position.describe(-4, 70, 8),
                new ChatText.Translated("mcbi.dimension.the_nether"),
                new ChatText.Translated("mcbi.time.hour")),
            new ChatText.Translated("mcbi.answers.death.cause", new ChatText.Plain("mob attack")),
            new ChatText.Translated(
                "mcbi.answers.death.killer",
                new ChatText.GameName("entity.minecraft.wither_skeleton", "Wither Skeleton"))),
        DeathAnswer.describeLastDeath(List.of(older, latest), NOW, Optional.empty()));
  }

  @Test
  void aDeathOnAServerHasOnlyItsPlace() {
    final Death death =
        new Death(
            Instant.parse("2026-12-10T12:00:00Z"),
            new Place("minecraft:overworld", 1, 2, 3),
            Optional.empty(),
            Optional.empty());

    assertEquals(1, DeathAnswer.describeLastDeath(List.of(death), NOW, Optional.empty()).size());
  }

  @Test
  void noDeathsSaysSo() {
    assertEquals(
        List.of(new ChatText.Translated("mcbi.answers.death.none")),
        DeathAnswer.describeLastDeath(List.of(), NOW, Optional.empty()));
  }

  @Test
  void theItemsOfThatDeathAreToldAndNoOthers() {
    final var place = new Place("minecraft:overworld", 1, 2, 3);
    final var death =
        new Death(Instant.parse("2026-12-13T09:00:00Z"), place, Optional.empty(), Optional.empty());
    final var items = new ItemsLeft.Disappearing(Duration.ofSeconds(250));
    final var elsewhere = new Place("minecraft:overworld", 1, 2, 4);

    assertEquals(
        new ChatText.Translated(
            "mcbi.answers.items.disappearing",
            new ChatText.Translated(
                "mcbi.duration.short.minutes_and_seconds",
                new ChatText.Plain(4),
                new ChatText.Plain(10))),
        DeathAnswer.describeLastDeath(List.of(death), NOW, Optional.of(new DroppedAt(place, items)))
            .getLast());
    assertEquals(
        1,
        DeathAnswer.describeLastDeath(
                List.of(death), NOW, Optional.of(new DroppedAt(elsewhere, items)))
            .size());
  }

  @Test
  void theLineAfterARespawnHasADistanceOnlyInTheDimensionOfTheDeath() {
    final var death = new Place("minecraft:overworld", 240, 64, -176);
    final ChatText overworld = new ChatText.Translated("mcbi.dimension.overworld");

    assertEquals(
        new ChatText.Translated(
            "mcbi.answers.sentences",
            new ChatText.Translated(
                "mcbi.answers.died.here",
                Position.describe(240, 64, -176),
                overworld,
                GroundDistance.describeBlocks(50)),
            new ChatText.Translated("mcbi.answers.items.gone")),
        DeathAnswer.describeRespawn(
            death,
            new Place("minecraft:overworld", 240, 90, -126),
            Optional.of(new DroppedAt(death, new ItemsLeft.Gone()))));
    assertEquals(
        new ChatText.Translated(
            "mcbi.answers.died.elsewhere", Position.describe(240, 64, -176), overworld),
        DeathAnswer.describeRespawn(
            death, new Place("minecraft:the_nether", 30, 64, -22), Optional.empty()));
  }
}
