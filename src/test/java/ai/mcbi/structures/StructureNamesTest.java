package ai.mcbi.structures;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class StructureNamesTest {
  private static final StructureNames NAMES = StructureNames.load();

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
        line("End Ship", "minecraft:elytra"),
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
    assertEquals(new StructureKind("village", "Village"), NAMES.kindOf("minecraft:village_snowy"));
    assertEquals(
        new StructureKind("ruined-portal", "Ruined Portal"),
        NAMES.kindOf("minecraft:ruined_portal_nether"));
    assertEquals(new StructureKind("end-city", "End City"), NAMES.kindOf("minecraft:end_city"));
  }

  @Test
  void aStructureIdInNoGroupIsItsOwnKind() {
    assertEquals(
        new StructureKind("othermod:dungeons/big_keep", "Dungeons Big Keep"),
        NAMES.kindOf("othermod:dungeons/big_keep"));
  }

  @Test
  void findsAGroupByItsKeyOnly() {
    assertEquals(
        Optional.of(new StructureKind("end-ship", "End Ship")), NAMES.groupByKey("end-ship"));
    assertEquals(Optional.empty(), NAMES.groupByKey("Village"));
    assertEquals(Optional.empty(), NAMES.groupByKey("minecraft:village_plains"));
  }

  private static StructureLine lineFor(String id) {
    return NAMES.lineFor(new FoundStructure(id, false));
  }

  private static StructureLine line(String name, String item) {
    return new StructureLine(name, Optional.of(item));
  }
}
