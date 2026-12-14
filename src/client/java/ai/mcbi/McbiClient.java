package ai.mcbi;

import ai.mcbi.access.FeatureAccess;
import ai.mcbi.answers.WorldAnswers;
import ai.mcbi.ask.AskCommand;
import ai.mcbi.ask.OracleClient;
import ai.mcbi.config.Config;
import ai.mcbi.config.ConfigFile;
import ai.mcbi.journal.ItemFormat;
import ai.mcbi.journal.JournalCommand;
import ai.mcbi.journal.JournalRecorder;
import ai.mcbi.journal.JournalStore;
import ai.mcbi.net.Site;
import ai.mcbi.structures.StructureNames;
import ai.mcbi.structures.StructureStack;
import java.nio.file.Path;
import java.util.Optional;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public final class McbiClient implements ClientModInitializer {
  private static final String SOURCE_URL =
      "https://github.com/lelandweeks/Minecraft-MCBI-BlockGPT-Mod";

  @Override
  public void onInitializeClient() {
    final Site site = Site.fromSystemProperty(userAgent());
    final Path configPath = FabricLoader.getInstance().getConfigDir().resolve(ConfigFile.NAME);
    final Config config = ConfigFile.load(configPath);
    final var access = new FeatureAccess();
    final var items = new ItemFormat();
    final Optional<JournalStore> journal =
        config.isJournalEnabled() ? Optional.of(new JournalStore(items)) : Optional.empty();
    journal.ifPresent(store -> new JournalRecorder(store, items, gameJournalFolder()).register());
    final StructureNames names = StructureNames.load();
    final var journalCommand = new JournalCommand(journal);
    final var worldAnswers = new WorldAnswers(journal, names, access, journalCommand);
    new McbiCommand(
            new AskCommand(new OracleClient(site), site, worldAnswers::run),
            journalCommand,
            worldAnswers)
        .register();
    new StructureStack(config, configPath, names, access).register();
  }

  private static Path gameJournalFolder() {
    return FabricLoader.getInstance().getGameDir().resolve("mcbi").resolve("journal");
  }

  private static String userAgent() {
    final String version =
        FabricLoader.getInstance()
            .getModContainer(Mcbi.MOD_ID)
            .orElseThrow()
            .getMetadata()
            .getVersion()
            .getFriendlyString();
    return "MCBI-BlockGPT/" + version + " (Minecraft Fabric mod; +" + SOURCE_URL + ")";
  }
}
