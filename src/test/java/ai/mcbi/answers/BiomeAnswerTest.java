package ai.mcbi.answers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ai.mcbi.journal.ChunkLoaded;
import ai.mcbi.journal.Place;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class BiomeAnswerTest {
  private static final Instant TIME = Instant.parse("2026-12-13T10:15:30Z");
  private static final String OVERWORLD = "minecraft:overworld";
  private static final String NETHER = "minecraft:the_nether";
  private static final Place PLAYER = new Place(OVERWORLD, 100, 64, -200);

  @Test
  void theNearestChunkInTheDimensionIsNamedByItsCenter() {
    final List<ChunkLoaded> chunks =
        List.of(
            chunk(OVERWORLD, 80, -22, "minecraft:cherry_grove"),
            chunk(NETHER, 6, -13, "minecraft:cherry_grove"),
            chunk(OVERWORLD, 6, -13, "minecraft:plains"),
            chunk(OVERWORLD, 75, -22, "minecraft:cherry_grove", "minecraft:meadow"));

    assertEquals(
        new ChatText.Translated(
            "mcbi.answers.biome.found",
            GameNames.biome("minecraft:cherry_grove"),
            Position.describe(1208, -344),
            GroundDistance.describeBlocks(1117)),
        BiomeAnswer.describeNearest(chunks, "minecraft:cherry_grove", PLAYER));
  }

  @Test
  void aBiomeSeenOnlyElsewhereNamesTheDimension() {
    assertEquals(
        new ChatText.Translated(
            "mcbi.answers.biome.other_dimension",
            GameNames.biome("minecraft:warped_forest"),
            DimensionNames.name(OVERWORLD),
            DimensionNames.name(NETHER)),
        BiomeAnswer.describeNearest(
            List.of(chunk(NETHER, 6, -13, "minecraft:warped_forest")),
            "minecraft:warped_forest",
            PLAYER));
  }

  @Test
  void aBiomeNeverSeenTakesTheArticleOfItsName() {
    assertEquals(
        new ChatText.Translated(
            "mcbi.answers.biome.none", GameNames.biome("minecraft:cherry_grove")),
        BiomeAnswer.describeNearest(List.of(), "minecraft:cherry_grove", PLAYER));
    assertEquals(
        new ChatText.Translated("mcbi.answers.biome.none_an", GameNames.biome("minecraft:ocean")),
        BiomeAnswer.describeNearest(List.of(), "minecraft:ocean", PLAYER));
  }

  private static ChunkLoaded chunk(String dimension, int x, int z, String... biomes) {
    return new ChunkLoaded(TIME, dimension, x, z, List.of(biomes));
  }
}
