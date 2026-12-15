package ai.mcbi.net;

public final class UserAgent {
  private static final String SOURCE_URL =
      "https://github.com/lelandweeks/Minecraft-MCBI-BlockGPT-Mod";

  private UserAgent() {}

  // mcbi.ai reads the mod version from this text to choose which answers the mod can take.
  public static String forVersion(String version) {
    return "MCBI-BlockGPT/" + version + " (Minecraft Fabric mod; +" + SOURCE_URL + ")";
  }
}
