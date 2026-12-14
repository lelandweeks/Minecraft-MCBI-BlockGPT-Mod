package ai.mcbi.answers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ai.mcbi.journal.BlockBox;
import ai.mcbi.journal.Place;
import ai.mcbi.journal.StructureSighting;
import ai.mcbi.structures.StructureKind;
import ai.mcbi.structures.StructureNames;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class StructureAnswersTest {
  private static final StructureNames NAMES = StructureNames.load();
  private static final String OVERWORLD = "minecraft:overworld";
  private static final String NETHER = "minecraft:the_nether";
  private static final String END = "minecraft:the_end";
  private static final Instant TIME = Instant.parse("2026-12-13T10:15:30Z");
  private static final Place ORIGIN = new Place(OVERWORLD, 0, 64, 0);
  private static final StructureKind VILLAGE = NAMES.groupByKey("village").orElseThrow();

  @Test
  void insideTheBoxSaysThePlayerIsInItAtTheStartChunkCorner() {
    final StructureSighting village =
        structure("minecraft:village_plains", OVERWORLD, -10, -20, 30, 40);

    assertEquals(
        new ChatText.Translated(
            "mcbi.answers.nearest.inside", plain("Village"), plain(-16), plain(-32)),
        StructureAnswers.findNearest(List.of(village), VILLAGE, NAMES, ORIGIN));
  }

  @Test
  void overTheBoxSaysItIsBelow() {
    final StructureSighting village =
        structure("minecraft:village_plains", OVERWORLD, -10, -20, 30, 40);

    assertEquals(
        new ChatText.Translated(
            "mcbi.answers.nearest.below", plain("Village"), plain(-16), plain(-32)),
        StructureAnswers.findNearest(
            List.of(village), VILLAGE, NAMES, new Place(OVERWORLD, 0, 120, 0)));
  }

  @Test
  void underTheBoxSaysItIsAbove() {
    final StructureSighting village =
        structure("minecraft:village_plains", OVERWORLD, -10, -20, 30, 40);

    assertEquals(
        new ChatText.Translated(
            "mcbi.answers.nearest.above", plain("Village"), plain(-16), plain(-32)),
        StructureAnswers.findNearest(
            List.of(village), VILLAGE, NAMES, new Place(OVERWORLD, 0, -40, 0)));
  }

  @Test
  void ofTwoTheNearestIsShownAtItsStartChunkCornerWithLocatesDistance() {
    final StructureSighting far =
        structure("minecraft:village_desert", OVERWORLD, 1000, 0, 1100, 50);
    final StructureSighting near = structure("minecraft:village_plains", OVERWORLD, 30, 40, 70, 80);

    // /locate would show x 16, z 32: start chunk (1, 2), and floor(sqrt(16² + 32²)) = 35.
    assertEquals(
        new ChatText.Translated(
            "mcbi.answers.nearest.found",
            plain("Village"),
            plain(16),
            plain(32),
            new ChatText.Translated("mcbi.answers.blocks", plain(35))),
        StructureAnswers.findNearest(List.of(far, near), VILLAGE, NAMES, ORIGIN));
  }

  @Test
  void buriedTreasureIsShownWithItsLocateOffset() {
    final StructureSighting treasure =
        structure("minecraft:buried_treasure", OVERWORLD, 105, 41, 107, 43);

    // Start chunk (6, 2), plus buried_treasures' locate_offset of 9: x 105, z 41, and
    // floor(sqrt(105² + 41²)) = 112.
    assertEquals(
        new ChatText.Translated(
            "mcbi.answers.nearest.found",
            plain("Buried Treasure"),
            plain(105),
            plain(41),
            new ChatText.Translated("mcbi.answers.blocks", plain(112))),
        StructureAnswers.findNearest(
            List.of(treasure), NAMES.groupByKey("buried-treasure").orElseThrow(), NAMES, ORIGIN));
  }

  @Test
  void theStructureThePlayerIsInComesBeforeOneWhosePositionIsNearer() {
    final StructureSighting around =
        structure("minecraft:village_plains", OVERWORLD, -200, -200, 50, 50);
    final StructureSighting near = structure("minecraft:village_snowy", OVERWORLD, 60, 0, 70, 10);

    assertEquals(
        new ChatText.Translated(
            "mcbi.answers.nearest.inside", plain("Village"), plain(-208), plain(-208)),
        StructureAnswers.findNearest(List.of(near, around), VILLAGE, NAMES, ORIGIN));
  }

  @Test
  void foundOnlyInAnotherDimensionNamesThatDimension() {
    final StructureSighting fortress = structure("minecraft:fortress", NETHER, 0, 0, 10, 10);

    assertEquals(
        new ChatText.Translated(
            "mcbi.answers.nearest.other_dimension",
            plain("Nether Fortress"),
            new ChatText.Translated("mcbi.dimension.overworld"),
            new ChatText.Joined(List.of(new ChatText.Translated("mcbi.dimension.the_nether")))),
        StructureAnswers.findNearest(
            List.of(fortress), NAMES.groupByKey("nether-fortress").orElseThrow(), NAMES, ORIGIN));
  }

  @Test
  void noneFoundSaysSo() {
    final StructureSighting fortress = structure("minecraft:fortress", NETHER, 0, 0, 10, 10);

    assertEquals(
        new ChatText.Translated("mcbi.answers.nearest.none", plain("Village")),
        StructureAnswers.findNearest(List.of(fortress), VILLAGE, NAMES, ORIGIN));
  }

  @Test
  void theNearestEndCityWithShipIsFoundAmongRecordedShipsOnly() {
    final List<StructureSighting> cities =
        List.of(
            endCity(Optional.empty(), 0, 0),
            endCity(Optional.of(false), 16, 0),
            endCity(Optional.of(true), 320, 0));

    assertEquals(
        new ChatText.Translated(
            "mcbi.answers.nearest.found",
            plain("End City with Ship"),
            plain(320),
            plain(0),
            new ChatText.Translated("mcbi.answers.blocks", plain(320))),
        StructureAnswers.findNearest(
            cities, NAMES.groupByKey("end-ship").orElseThrow(), NAMES, new Place(END, 0, 200, 0)));
  }

  @Test
  void citiesWithAndWithoutShipAreListedApartAndACityWithoutShipInformationIsAnEndCity() {
    final List<StructureSighting> cities =
        List.of(
            endCity(Optional.empty(), 160, 0),
            endCity(Optional.of(false), 320, 0),
            endCity(Optional.of(true), 640, 0));

    assertEquals(
        List.of(
            new ChatText.Translated(
                "mcbi.answers.structures.header",
                new ChatText.Translated("mcbi.dimension.the_end")),
            new ChatText.Translated(
                "mcbi.answers.structures.kind",
                plain("End City"),
                plain(2),
                plain(160),
                plain(0),
                new ChatText.Translated("mcbi.answers.blocks", plain(160))),
            new ChatText.Translated(
                "mcbi.answers.structures.kind",
                plain("End City with Ship"),
                plain(1),
                plain(640),
                plain(0),
                new ChatText.Translated("mcbi.answers.blocks", plain(640)))),
        StructureAnswers.listKinds(cities, NAMES, new Place(END, 0, 200, 0)));
  }

  @Test
  void listsKindsNearestFirstWithCountsAndOtherDimensions() {
    final List<StructureSighting> structures =
        List.of(
            structure("minecraft:village_plains", OVERWORLD, 100, 0, 120, 0),
            structure("minecraft:village_snowy", OVERWORLD, 200, 0, 220, 0),
            structure("minecraft:mineshaft", OVERWORLD, -5, -5, 5, 5),
            structure("minecraft:fortress", NETHER, 0, 0, 10, 10),
            structure("minecraft:ruined_portal_nether", NETHER, 0, 0, 10, 10),
            structure("minecraft:ruined_portal", OVERWORLD, 0, 300, 10, 310));

    assertEquals(
        List.of(
            new ChatText.Translated(
                "mcbi.answers.structures.header",
                new ChatText.Translated("mcbi.dimension.overworld")),
            new ChatText.Translated(
                "mcbi.answers.structures.kind_inside",
                plain("Mineshaft"),
                plain(1),
                plain(-16),
                plain(-16)),
            new ChatText.Translated(
                "mcbi.answers.structures.kind",
                plain("Village"),
                plain(2),
                plain(96),
                plain(0),
                new ChatText.Translated("mcbi.answers.blocks", plain(96))),
            new ChatText.Translated(
                "mcbi.answers.structures.kind",
                plain("Ruined Portal"),
                plain(1),
                plain(0),
                plain(288),
                new ChatText.Translated("mcbi.answers.blocks", plain(288))),
            new ChatText.Translated(
                "mcbi.answers.structures.other_dimensions",
                new ChatText.Joined(
                    List.of(new ChatText.Translated("mcbi.dimension.the_nether"))))),
        StructureAnswers.listKinds(structures, NAMES, ORIGIN));
  }

  @Test
  void listsAtMostTenKindsThenHowManyMore() {
    final List<String> ids =
        List.of(
            "village_plains",
            "ancient_city",
            "stronghold",
            "mansion",
            "monument",
            "pillager_outpost",
            "mineshaft",
            "ruined_portal",
            "jungle_pyramid",
            "desert_pyramid",
            "swamp_hut",
            "igloo");
    final List<StructureSighting> structures = new ArrayList<>();
    for (int i = 0; i < ids.size(); i++) {
      structures.add(
          structure("minecraft:" + ids.get(i), OVERWORLD, 100 * (i + 1), 0, 100 * (i + 1), 0));
    }

    final List<ChatText> lines = StructureAnswers.listKinds(structures, NAMES, ORIGIN);

    assertEquals(12, lines.size());
    assertEquals(
        new ChatText.Translated("mcbi.answers.structures.more", plain(2)), lines.getLast());
  }

  @Test
  void noStructuresAnywhereSaysWhatTheJournalKnows() {
    assertEquals(
        List.of(new ChatText.Translated("mcbi.answers.structures.none")),
        StructureAnswers.listKinds(List.of(), NAMES, ORIGIN));
  }

  @Test
  void noStructuresHereButSomeElsewhere() {
    final StructureSighting fortress = structure("minecraft:fortress", NETHER, 0, 0, 10, 10);

    assertEquals(
        List.of(
            new ChatText.Translated(
                "mcbi.answers.structures.none_here",
                new ChatText.Translated("mcbi.dimension.overworld"),
                new ChatText.Joined(
                    List.of(new ChatText.Translated("mcbi.dimension.the_nether"))))),
        StructureAnswers.listKinds(List.of(fortress), NAMES, ORIGIN));
  }

  private static ChatText plain(String text) {
    return new ChatText.Plain(text);
  }

  private static ChatText plain(long number) {
    return new ChatText.Plain(number);
  }

  private static StructureSighting structure(
      String id, String dimension, int minX, int minZ, int maxX, int maxZ) {
    return new StructureSighting(
        TIME,
        id,
        dimension,
        minX >> 4,
        minZ >> 4,
        new BlockBox(minX, -10, minZ, maxX, 80, maxZ),
        Optional.empty());
  }

  // x and z are multiples of 16, the corner of the city's start chunk; its box lies below y 200.
  private static StructureSighting endCity(Optional<Boolean> hasShip, int x, int z) {
    return new StructureSighting(
        TIME,
        "minecraft:end_city",
        END,
        x >> 4,
        z >> 4,
        new BlockBox(x, 40, z, x + 10, 100, z + 10),
        hasShip);
  }
}
