package ai.mcbi.pictures;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PictureSizeTest {
  // The game's function throws for a factor that does not divide both sides.
  @Test
  void theFactorDividesBothSides() {
    assertEquals(6, PictureSize.shrinkFactor(1920, 1080));
    assertEquals(12, PictureSize.shrinkFactor(3840, 2160));
    assertEquals(2, PictureSize.shrinkFactor(854, 480));
    assertEquals(1, PictureSize.shrinkFactor(1366, 767));
    assertEquals(1, PictureSize.shrinkFactor(200, 100));
  }

  @Test
  void theMiddleOfTheWindowIsKept() {
    assertEquals(new PictureSize.Crop(0, 0, 384, 216), PictureSize.crop(384, 216));
    assertEquals(new PictureSize.Crop(48, 0, 384, 216), PictureSize.crop(480, 216));
    assertEquals(new PictureSize.Crop(0, 45, 480, 270), PictureSize.crop(480, 360));
  }
}
