package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

// The messages are built as the game's LocateCommand builds them.
class LocateAnswerTest {
  private static final String NETHER = "minecraft:the_nether";
  private static final Instant TIME = Instant.parse("2026-12-13T10:15:30Z");
  private static final String KEY = "commands.locate.structure.success";

  @BeforeAll
  static void startGame() {
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
  }

  @Test
  void readsAStructureId() {
    assertEquals(
        located("minecraft:fortress"),
        read(Component.translatable(KEY, "minecraft:fortress", coordinates(-160, "~", 48), 167)));
  }

  @Test
  void readsATagWithoutTheStructureFoundForIt() {
    assertEquals(
        located("#minecraft:village"),
        read(
            Component.translatable(
                KEY,
                "#minecraft:village (minecraft:village_plains)",
                coordinates(-160, "~", 48),
                167)));
  }

  @Test
  void readsTheMessageAsAServerSendsIt() {
    final Component sent =
        Component.translatable(
            KEY, "#minecraft:village (minecraft:village_plains)", coordinates(-160, "~", 48), 167);
    final Tag encoded =
        ComponentSerialization.CODEC.encodeStart(NbtOps.INSTANCE, sent).getOrThrow();

    assertEquals(
        located("#minecraft:village"),
        read(ComponentSerialization.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow()));
  }

  @Test
  void recordsNothingFromPlainTextThatLooksTheSame() {
    assertEquals(
        Optional.empty(),
        read(
            Component.literal(
                "The nearest minecraft:fortress is at [-160, ~, 48] (167 blocks away)")));
  }

  @Test
  void knowsTheAnswerThatNothingWasFound() {
    final Component notFound =
        Component.translatable("commands.locate.structure.not_found", "minecraft:fortress");

    assertEquals(
        Optional.of("minecraft:fortress"),
        LocateAnswer.readNotFound(Component.empty().append(notFound)));
    assertEquals(
        Optional.empty(),
        LocateAnswer.readNotFound(Component.literal("Could not find a structure")));
  }

  @Test
  void recordsNothingFromTheAnswerForABiome() {
    assertEquals(
        Optional.empty(),
        read(
            Component.translatable(
                "commands.locate.biome.success",
                "minecraft:plains",
                coordinates(-160, "64", 48),
                167)));
  }

  @Test
  void recordsNothingWhenAPartIsNotTheExpectedKind() {
    final Component coordinates = coordinates(-160, "~", 48);
    final List<Component> messages =
        List.of(
            Component.translatable(KEY),
            Component.translatable(KEY, "minecraft:fortress", coordinates),
            Component.translatable(KEY, Component.literal("minecraft:fortress"), coordinates, 167),
            Component.translatable(KEY, "minecraft:fortress", "[-160, ~, 48]", 167),
            Component.translatable(KEY, "minecraft:fortress", coordinates, "167"),
            Component.translatable(KEY, "minecraft:fortress", coordinates("-160", "~", 48), 167),
            Component.translatable(KEY, "minecraft:fortress", coordinates(-160, 64, 48), 167),
            Component.translatable(
                KEY, "minecraft:fortress", Component.translatable("chat.square_brackets"), 167));

    for (Component message : messages) {
      assertEquals(Optional.empty(), read(message), message::toString);
    }
  }

  @Test
  void recordsNothingWhenTheNameIsNeitherAnIdNorATag() {
    final List<String> names =
        List.of(
            "",
            "fortress",
            "Nether Fortress",
            "minecraft:Fortress",
            "#minecraft:village",
            "#minecraft:village minecraft:village_plains",
            "minecraft:village (minecraft:village_plains)",
            "#minecraft:village (minecraft:village_plains) ");

    for (String name : names) {
      assertEquals(
          Optional.empty(),
          read(Component.translatable(KEY, name, coordinates(-160, "~", 48), 167)),
          name);
    }
  }

  private static Optional<LocatedStructure> located(String id) {
    return Optional.of(new LocatedStructure(TIME, id, NETHER, -160, 48, LocateSource.LOCATE));
  }

  private static Optional<LocatedStructure> read(Component message) {
    return LocateAnswer.read(message, NETHER, TIME);
  }

  private static Component coordinates(Object x, Object y, Object z) {
    return ComponentUtils.wrapInSquareBrackets(Component.translatable("chat.coordinates", x, y, z));
  }
}
