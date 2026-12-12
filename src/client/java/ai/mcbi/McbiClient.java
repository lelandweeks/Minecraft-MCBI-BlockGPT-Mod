package ai.mcbi;

import ai.mcbi.ask.AskCommand;
import ai.mcbi.ask.OracleClient;
import ai.mcbi.config.Config;
import ai.mcbi.config.ConfigFile;
import ai.mcbi.net.Site;
import ai.mcbi.structures.StructureNames;
import ai.mcbi.structures.StructureStack;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public final class McbiClient implements ClientModInitializer {
  private static final String SOURCE_URL =
      "https://github.com/lelandweeks/Minecraft-MCBI-BlockGPT-Mod";

  @Override
  public void onInitializeClient() {
    final Site site = Site.fromSystemProperty(userAgent());
    new AskCommand(new OracleClient(site), site).register();
    final Config config =
        ConfigFile.load(FabricLoader.getInstance().getConfigDir().resolve(ConfigFile.NAME));
    new StructureStack(config.corner(), StructureNames.load()).register();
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
