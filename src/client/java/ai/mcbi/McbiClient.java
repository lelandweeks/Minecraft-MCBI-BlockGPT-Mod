package ai.mcbi;

import ai.mcbi.ask.AskCommand;
import ai.mcbi.ask.OracleClient;
import ai.mcbi.config.ConfigFile;
import ai.mcbi.net.Site;
import ai.mcbi.structures.StructureNames;
import ai.mcbi.structures.StructureStack;
import java.nio.file.Path;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public final class McbiClient implements ClientModInitializer {
  private static final String SOURCE_URL =
      "https://github.com/lelandweeks/Minecraft-MCBI-BlockGPT-Mod";

  @Override
  public void onInitializeClient() {
    final Site site = Site.fromSystemProperty(userAgent());
    new AskCommand(new OracleClient(site), site).register();
    final Path configPath = FabricLoader.getInstance().getConfigDir().resolve(ConfigFile.NAME);
    new StructureStack(ConfigFile.load(configPath), configPath, StructureNames.load()).register();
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
