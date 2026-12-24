package ai.mcbi.measurement;

import ai.mcbi.Mcbi;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.client.gui.screens.TitleScreen;

// Makes a world for each seed, samples its chunks and compares the guesses with the structures the
// game placed. How to run it is in docs/structure-guesses.md.
public final class StructureGuessMeasurement implements FabricClientGameTest {
  // Chosen: a free port apart from those the game tests use.
  private static final String SERVER_PORT = "47713";

  @Override
  public void runTest(ClientGameTestContext context) {
    final Path folder = Path.of(System.getProperty("mcbi.measurement.folder"));
    final List<SampleFile> files = new ArrayList<>();
    for (String seed : System.getProperty("mcbi.measurement.seeds").split(",")) {
      final SampleFile file = SampleFile.of(folder, seed);
      if (!file.exists()) {
        sample(context, seed, file);
      }
      files.add(file);
    }
    // Making a server leaves the world creation screen open, and a test must end on the title
    // screen.
    context.setScreen(TitleScreen::new);
    new GuessReport(folder).write(files);
  }

  private static void sample(ClientGameTestContext context, String seed, SampleFile file) {
    final long start = System.nanoTime();
    try (TestDedicatedServerContext server =
        context
            .worldBuilder()
            .setUseConsistentSettings(false)
            .adjustSettings(settings -> settings.setSeed(seed))
            .createServer(properties())) {
      final List<ChunkSample> samples = new WorldSampler(context, server, seed).sample();
      file.write(samples);
      Mcbi.LOGGER.info(
          "Sampled {} chunks of seed {} in {} s",
          samples.size(),
          seed,
          (System.nanoTime() - start) / 1_000_000_000L);
    }
  }

  private static Properties properties() {
    final var properties = new Properties();
    properties.setProperty("server-port", SERVER_PORT);
    // Generating a batch holds up the server's tick for longer than its watchdog allows.
    properties.setProperty("max-tick-time", "-1");
    // An empty server otherwise stops ticking after a minute, and never unloads a chunk.
    properties.setProperty("pause-when-empty-seconds", "0");
    return properties;
  }
}
