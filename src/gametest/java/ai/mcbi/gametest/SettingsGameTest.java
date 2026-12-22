package ai.mcbi.gametest;

import ai.mcbi.config.ConfigFile;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;

// Changes a setting and saves it with Done, then changes it again and drops that with Cancel.
public final class SettingsGameTest implements FabricClientGameTest {
  private static final String CORNER = "mcbi.settings.structure_stack_corner";
  private static final String LOWER_LEFT = "mcbi.settings.corner.lower_left";
  private static final String LOWER_RIGHT = "mcbi.settings.corner.lower_right";
  // The button goes through the corners in this order.
  private static final List<String> CORNERS_BACK_TO_LOWER_LEFT =
      List.of(LOWER_RIGHT, "mcbi.settings.corner.upper_left", "mcbi.settings.corner.upper_right");

  @Override
  public void runTest(ClientGameTestContext context) {
    try (TestSingleplayerContext world = context.worldBuilder().create()) {
      final var player = new TestPlayer(context, world.getServer());
      expectSavedCorner("lower_left");

      final SettingsPage saved = SettingsPage.open(context, player);
      saved.press(CORNER, LOWER_LEFT);
      player.takeScreenshot("settings");
      saved.done();
      expectSavedCorner("lower_right");

      final SettingsPage cancelled = SettingsPage.open(context, player);
      cancelled.press(CORNER, LOWER_RIGHT);
      cancelled.cancel();
      expectSavedCorner("lower_right");

      final SettingsPage restored = SettingsPage.open(context, player);
      CORNERS_BACK_TO_LOWER_LEFT.forEach(corner -> restored.press(CORNER, corner));
      restored.done();
      expectSavedCorner("lower_left");
    }
  }

  private static void expectSavedCorner(String expected) {
    final Path file = FabricLoader.getInstance().getConfigDir().resolve(ConfigFile.NAME);
    final String saved = ConfigFile.read(file).orElseThrow().structureStackCorner().configName();
    if (!saved.equals(expected)) {
      throw new AssertionError(file + " holds the corner " + saved + " and not " + expected);
    }
  }
}
