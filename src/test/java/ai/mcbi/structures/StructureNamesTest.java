package ai.mcbi.structures;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class StructureNamesTest {
  private static final StructureNames NAMES = StructureNames.load();

  // The game's own data pack, which holds its structure tags, needs both.
  @BeforeAll
  static void startGame() {
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
  }

  @Test
  void namesAStructureByItsSeedMapGroup() {
    assertEquals(line("Village", "minecraft:bell"), lineFor("minecraft:village_plains"));
    assertEquals(
        line("Abandoned Camp", "minecraft:campfire"),
        lineFor("minecraft:abandoned_camp_pale_garden"));
    assertEquals(
        line("Ruined Portal", "minecraft:crying_obsidian"),
        lineFor("minecraft:ruined_portal_nether"));
    assertEquals(
        line("Pillager Outpost", "minecraft:crossbow"), lineFor("minecraft:pillager_outpost"));
  }

  @Test
  void splitsEndCitiesByTheirShip() {
    assertEquals(
        line("End City", "minecraft:shulker_shell"),
        NAMES.lineFor(new FoundStructure("minecraft:end_city", false)));
    assertEquals(
        line("End City with Ship", "minecraft:elytra"),
        NAMES.lineFor(new FoundStructure("minecraft:end_city", true)));
  }

  @Test
  void namesAnUnknownStructureFromItsIdWithNoIcon() {
    assertEquals(new StructureLine("Sky Tower", Optional.empty()), lineFor("minecraft:sky_tower"));
    assertEquals(
        new StructureLine("Village Plains", Optional.empty()), lineFor("othermod:village_plains"));
    assertEquals(
        new StructureLine("Dungeons Big Keep", Optional.empty()),
        lineFor("othermod:dungeons/big_keep"));
  }

  @Test
  void mapsAStructureIdToItsSeedMapGroup() {
    assertEquals(new StructureKind("village", "Village"), kindOf("minecraft:village_snowy"));
    assertEquals(
        new StructureKind("ruined-portal", "Ruined Portal"),
        kindOf("minecraft:ruined_portal_nether"));
  }

  @Test
  void anEndCityWithAShipIsAnEndCityWithShip() {
    assertEquals(new StructureKind("end-city", "End City"), kindOf("minecraft:end_city"));
    assertEquals(
        new StructureKind("end-ship", "End City with Ship"),
        NAMES.kindOf(new FoundStructure("minecraft:end_city", true)));
  }

  @Test
  void aStructureIdInNoGroupIsItsOwnKind() {
    assertEquals(
        new StructureKind("othermod:dungeons/big_keep", "Dungeons Big Keep"),
        kindOf("othermod:dungeons/big_keep"));
  }

  @Test
  void aTagWhoseStructuresAreInOneGroupIsThatGroup() {
    assertEquals(
        new StructureKind("village", "Village"), NAMES.kindOfIdOrTag("#minecraft:village"));
    assertEquals(
        new StructureKind("buried-treasure", "Buried Treasure"),
        NAMES.kindOfIdOrTag("#minecraft:on_treasure_maps"));
  }

  @Test
  void aTagOfSeveralGroupsOrOneTheGameDoesNotHaveIsNamedByTheTag() {
    for (String tag :
        List.of("#minecraft:dolphin_located", "#minecraft:sky_towers", "#othermod:village")) {
      assertEquals(new StructureKind(tag, tag), NAMES.kindOfIdOrTag(tag));
    }
  }

  @Test
  void aTagInsideATagIsReadToo() {
    assertEquals(
        Set.of(
            "minecraft:ocean_ruin_cold",
            "minecraft:ocean_ruin_warm",
            "minecraft:shipwreck",
            "minecraft:shipwreck_beached"),
        GameStructureTags.structuresIn("#minecraft:dolphin_located"));
  }

  @Test
  void findsAGroupByItsKeyOnly() {
    assertEquals(
        Optional.of(new StructureKind("end-ship", "End City with Ship")),
        NAMES.groupByKey("end-ship"));
    assertEquals(Optional.empty(), NAMES.groupByKey("Village"));
    assertEquals(Optional.empty(), NAMES.groupByKey("minecraft:village_plains"));
  }

  private static StructureKind kindOf(String id) {
    return NAMES.kindOf(new FoundStructure(id, false));
  }

  private static StructureLine lineFor(String id) {
    return NAMES.lineFor(new FoundStructure(id, false));
  }

  private static StructureLine line(String name, String item) {
    return new StructureLine(name, Optional.of(item));
  }
}
