package ai.mcbi.net;

public final class UserAgent {
  private static final String SOURCE_URL =
      "https://github.com/lelandweeks/Minecraft-MCBI-BlockGPT-Mod";

  private UserAgent() {}

  // mcbi.ai chooses which answers the mod can take by its version, and shows a player the Minecraft
  // version of each linked mod. The mod version names only a release line.
  public static String forVersions(String modVersion, String minecraftVersion) {
    return "MCBI-BlockGPT/"
        + modVersion
        + " (Minecraft "
        + minecraftVersion
        + "; Fabric mod; +"
        + SOURCE_URL
        + ")";
  }
}
