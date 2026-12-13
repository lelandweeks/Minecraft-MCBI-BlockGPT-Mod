package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ContainerScreensTest {
  @Test
  void chestScreenFitsEveryChestAndBarrel() {
    assertTrue(ContainerScreens.fits("minecraft:generic_9x3", "minecraft:chest"));
    assertTrue(ContainerScreens.fits("minecraft:generic_9x3", "minecraft:trapped_chest"));
    assertTrue(
        ContainerScreens.fits("minecraft:generic_9x3", "minecraft:waxed_oxidized_copper_chest"));
    assertTrue(ContainerScreens.fits("minecraft:generic_9x3", "minecraft:barrel"));
    assertTrue(ContainerScreens.fits("minecraft:generic_9x3", ContainerScreens.ENDER_CHEST));
  }

  @Test
  void doubleChestScreenFitsChestsButNotBarrels() {
    assertTrue(ContainerScreens.fits("minecraft:generic_9x6", "minecraft:copper_chest"));
    assertFalse(ContainerScreens.fits("minecraft:generic_9x6", "minecraft:barrel"));
    assertFalse(ContainerScreens.fits("minecraft:generic_9x6", ContainerScreens.ENDER_CHEST));
  }

  @Test
  void shulkerScreenFitsShulkerBoxesOfEveryColor() {
    assertTrue(ContainerScreens.fits("minecraft:shulker_box", "minecraft:shulker_box"));
    assertTrue(ContainerScreens.fits("minecraft:shulker_box", "minecraft:light_gray_shulker_box"));
    assertFalse(ContainerScreens.fits("minecraft:shulker_box", "minecraft:chest"));
  }

  @Test
  void screenDoesNotFitAnotherContainersBlock() {
    assertFalse(ContainerScreens.fits("minecraft:generic_9x3", "minecraft:shulker_box"));
    assertFalse(ContainerScreens.fits("minecraft:hopper", "minecraft:dropper"));
    assertFalse(ContainerScreens.fits("minecraft:furnace", "minecraft:smoker"));
    assertTrue(ContainerScreens.fits("minecraft:generic_3x3", "minecraft:dropper"));
  }

  @Test
  void screensNoContainerBlockOpensAreNotRecorded() {
    assertFalse(ContainerScreens.isRecorded("minecraft:generic_9x1"));
    assertFalse(ContainerScreens.isRecorded("minecraft:crafting"));
    assertFalse(ContainerScreens.fits("minecraft:crafting", "minecraft:crafting_table"));
  }
}
