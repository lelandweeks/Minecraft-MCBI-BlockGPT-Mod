package ai.mcbi.port;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

// The client calls whose form differs between Minecraft release lines. Each line has its own
// copy. Client thread only.
public final class ClientGameCalls {
  private ClientGameCalls() {}

  public static void showInChat(Component message) {
    Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(message);
  }
}
