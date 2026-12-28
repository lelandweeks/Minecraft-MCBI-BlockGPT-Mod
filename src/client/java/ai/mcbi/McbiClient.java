package ai.mcbi;

import ai.mcbi.access.FeatureAccess;
import ai.mcbi.account.AccountClient;
import ai.mcbi.account.AccountFile;
import ai.mcbi.account.AccountLink;
import ai.mcbi.account.AccountState;
import ai.mcbi.account.StartupAccount;
import ai.mcbi.answers.DeathLine;
import ai.mcbi.answers.DroppedItems;
import ai.mcbi.answers.ItemsTimerLines;
import ai.mcbi.answers.WorldAnswers;
import ai.mcbi.ask.AskCommand;
import ai.mcbi.ask.OracleClient;
import ai.mcbi.config.ConfigFile;
import ai.mcbi.config.ConfigState;
import ai.mcbi.estimates.ServerEstimates;
import ai.mcbi.journal.ItemFormat;
import ai.mcbi.journal.JournalCommand;
import ai.mcbi.journal.JournalRecorder;
import ai.mcbi.journal.JournalStore;
import ai.mcbi.journal.WorldIds;
import ai.mcbi.net.Site;
import ai.mcbi.net.TokenHeaders;
import ai.mcbi.net.UserAgent;
import ai.mcbi.pictures.PortalPictures;
import ai.mcbi.places.PlaceNaming;
import ai.mcbi.portals.NewPortalLine;
import ai.mcbi.settings.Settings;
import ai.mcbi.structures.StructureNames;
import ai.mcbi.structures.StructureStack;
import ai.mcbi.sync.SyncClient;
import ai.mcbi.sync.WorldHistory;
import ai.mcbi.sync.WorldSync;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public final class McbiClient implements ClientModInitializer {
  private static final Identifier KEY_CATEGORY =
      Identifier.fromNamespaceAndPath(Mcbi.MOD_ID, "mcbi");

  @Override
  public void onInitializeClient() {
    final String minecraftVersion = SharedConstants.getCurrentVersion().name();
    final Site site =
        Site.fromSystemProperty(UserAgent.forVersions(modVersion(), minecraftVersion));
    final Path configFolder = FabricLoader.getInstance().getConfigDir();
    final Path configPath = configFolder.resolve(ConfigFile.NAME);
    final var config = new ConfigState(configPath, ConfigFile.load(configPath));
    // Read before the journal's thread gets worldIds, so the two threads never use it at once.
    final var worldIds = new WorldIds(gameFolder().resolve(WorldIds.COMPUTER_FILE));
    final Path homeFolder = Path.of(System.getProperty("user.home"));
    final Optional<Path> accountPath =
        worldIds.deviceId().map(deviceId -> AccountFile.path(homeFolder, deviceId));
    final Path oldAccountPath = configFolder.resolve(StartupAccount.OLD_NAME);
    final var accountState =
        new AccountState(accountPath, StartupAccount.load(accountPath, oldAccountPath));
    final var access = new FeatureAccess(accountState);
    final var items = new ItemFormat();
    final var journal = new JournalStore(items, worldIds);
    // Waits for the journal's thread, so never on the client thread.
    final var headers = new TokenHeaders(() -> journal.deviceId().join());
    final var accountClient = new AccountClient(site, headers);
    final var account = new AccountLink(accountClient, accountState, config);
    account.register();
    final var history = new WorldHistory(accountState, config);
    final var recorder =
        new JournalRecorder(journal, items, gameFolder().resolve("journal"), config);
    recorder.register();
    final var pictures = new PortalPictures(journal, config);
    pictures.register();
    final var droppedItems = new DroppedItems(config);
    droppedItems.register();
    final var itemsTimers = new ItemsTimerLines(config, access, droppedItems);
    itemsTimers.register();
    new NewPortalLine(access).register();
    recorder.onRespawn(new DeathLine(config, access, droppedItems)::show);
    final var sync = new WorldSync(journal, new SyncClient(site, headers, account::tokenRefused));
    sync.register();
    history.register(sync::allow);
    // Runs after the recorder has closed the world.
    ClientLifecycleEvents.CLIENT_STOPPING.register(minecraft -> {
      sync.shutdown();
      journal.shutdown();
    });
    final KeyMapping.Category keys = KeyMapping.Category.register(KEY_CATEGORY);
    final StructureNames names = StructureNames.load();
    final var journalCommand = new JournalCommand(journal, config);
    final var placeNaming =
        new PlaceNaming(
            new PlaceNaming.Services(journal, history, sync, accountClient, account, names));
    placeNaming.register();
    final var estimates = new ServerEstimates(config);
    estimates.register();
    final var settings =
        new Settings(
            new Settings.Sources(
                config, journal, recorder, account, sync, access, names, estimates, pictures),
            keys);
    settings.register();
    final var worldAnswers =
        new WorldAnswers(
            new WorldAnswers.Sources(
                journal,
                recorder,
                config,
                names,
                access,
                journalCommand,
                placeNaming,
                account,
                droppedItems,
                settings));
    new McbiCommand(
            new McbiCommand.Targets(
                new AskCommand(
                    new AskCommand.Sources(
                        new OracleClient(site, headers, account::tokenRefused),
                        site,
                        worldAnswers::run,
                        account,
                        journal)),
                journalCommand,
                worldAnswers,
                settings,
                account))
        .register();
    new StructureStack(
            new StructureStack.Sources(
                config, names, access, estimates, List.of(itemsTimers::lines, pictures::lines)),
            keys)
        .register();
  }

  // The mod's folder in the game folder.
  private static Path gameFolder() {
    return FabricLoader.getInstance().getGameDir().resolve("mcbi");
  }

  private static String modVersion() {
    return FabricLoader.getInstance()
        .getModContainer(Mcbi.MOD_ID)
        .orElseThrow()
        .getMetadata()
        .getVersion()
        .getFriendlyString();
  }
}
