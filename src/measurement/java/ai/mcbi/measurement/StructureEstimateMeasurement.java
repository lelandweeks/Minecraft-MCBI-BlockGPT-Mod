package ai.mcbi.measurement;

import ai.mcbi.Mcbi;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.impl.client.gametest.context.TestDedicatedServerContextImpl;
import net.fabricmc.fabric.impl.client.gametest.util.DedicatedServerImplUtil;
import net.minecraft.client.gui.screens.TitleScreen;

// Samples the chunks of new worlds, or of one saved world, and compares the estimates with the
// structures the game placed. How to run it is in docs/structure-estimates.md.
public final class StructureEstimateMeasurement implements FabricClientGameTest {
  // Chosen: a free port apart from those the game tests use.
  private static final String SERVER_PORT = "47713";

  @Override
  public void runTest(ClientGameTestContext context) {
    final Path folder = Path.of(System.getProperty("mcbi.measurement.folder"));
    final Optional<String> savedWorld =
        Optional.ofNullable(System.getProperty("mcbi.measurement.world"));
    if (System.getProperty("mcbi.measurement.record") != null) {
      recordPieces(context, folder);
    } else if (savedWorld.isPresent()) {
      measureSavedWorld(context, folder, savedWorld.get());
    } else {
      measureNewWorlds(context, folder);
    }
  }

  private static void recordPieces(ClientGameTestContext context, Path folder) {
    final var recorder = new PieceRecorder();
    for (String seed : System.getProperty("mcbi.measurement.record").split(",")) {
      try (TestDedicatedServerContext server = newWorld(context, seed)) {
        recorder.record(server, seed);
      }
      Mcbi.LOGGER.info("Recorded seed {}", seed);
    }
    context.setScreen(TitleScreen::new);
    recorder.write(folder.resolve("recorded-pieces.json"));
  }

  private static void measureNewWorlds(ClientGameTestContext context, Path folder) {
    final List<SampleFile> files = new ArrayList<>();
    for (String seed : System.getProperty("mcbi.measurement.seeds").split(",")) {
      final SampleFile file = SampleFile.of(folder, seed);
      if (!file.exists()) {
        file.write(samples -> sampleNewWorld(context, seed, samples));
        Mcbi.LOGGER.info("Sampled seed {}", seed);
      }
      files.add(file);
    }
    // Making a server leaves the world creation screen open, and a test must end on the title
    // screen.
    context.setScreen(TitleScreen::new);
    new EstimateReport(folder.resolve("report.md")).writeForNewWorlds(files);
  }

  private static void sampleNewWorld(
      ClientGameTestContext context, String seed, Consumer<ChunkSample> samples) {
    try (TestDedicatedServerContext server = newWorld(context, seed)) {
      new WorldSampler(server, new ChunkSampler(context, server, samples), seed).sample();
    }
  }

  private static TestDedicatedServerContext newWorld(ClientGameTestContext context, String seed) {
    return context
        .worldBuilder()
        .setUseConsistentSettings(false)
        .adjustSettings(settings -> settings.setSeed(seed))
        .createServer(properties());
  }

  private static void measureSavedWorld(ClientGameTestContext context, Path folder, String world) {
    final SampleFile file = SampleFile.ofSavedWorld(folder);
    if (!file.exists()) {
      file.write(samples -> sampleSavedWorld(context, world, samples));
    }
    new EstimateReport(folder.resolve("report-saved-world.md")).writeForSavedWorld(file);
  }

  private static void sampleSavedWorld(
      ClientGameTestContext context, String world, Consumer<ChunkSample> samples) {
    final Properties properties = properties();
    properties.setProperty("level-name", world);
    // The game test API starts a server only on a world it makes, so this uses the class behind it.
    try (TestDedicatedServerContext server =
        new TestDedicatedServerContextImpl(
            context, DedicatedServerImplUtil.start(context, properties))) {
      new SavedWorldSampler(server, new ChunkSampler(context, server, samples)).sample();
    }
  }

  private static Properties properties() {
    final var properties = new Properties();
    properties.setProperty("server-port", SERVER_PORT);
    // Loading a batch holds up the server's tick for longer than its watchdog allows.
    properties.setProperty("max-tick-time", "-1");
    // An empty server otherwise stops ticking after a minute, and never unloads a chunk.
    properties.setProperty("pause-when-empty-seconds", "0");
    return properties;
  }
}
