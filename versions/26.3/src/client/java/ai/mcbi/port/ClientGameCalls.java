package ai.mcbi.port;

import java.util.Optional;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

// The client calls whose form differs between Minecraft release lines. Each line has its own
// copy. Client thread only.
public final class ClientGameCalls {
  // The HUD draws no widgets, so its mouse position is never read.
  private static final int NO_MOUSE = -1;

  private ClientGameCalls() {}

  public static ChatComponent chat() {
    return Minecraft.getInstance().gui.hud.getChat();
  }

  public static void showInChat(Component message) {
    chat().addClientSystemMessage(message);
  }

  public static void showOverlay(Component message) {
    Minecraft.getInstance().gui.hud.setOverlayMessage(message, false);
  }

  public static Optional<Screen> screen() {
    return Optional.ofNullable(Minecraft.getInstance().gui.screen());
  }

  // An empty screen closes the one shown.
  public static void setScreen(Optional<Screen> screen) {
    Minecraft.getInstance().gui.setScreen(screen.orElse(null));
  }

  public static ToastManager toasts() {
    return Minecraft.getInstance().gui.toastManager();
  }

  public static void registerKey(KeyMapping key) {
    KeyMappingHelper.registerKeyMapping(key);
  }

  // draw runs every frame, so it only draws what is already computed.
  public static void drawBeforeChat(Identifier id, Consumer<Drawing> draw) {
    HudElementRegistry.attachElementBefore(
        VanillaHudElements.CHAT,
        id,
        (graphics, tick) ->
            draw.accept(
                new GuiDrawing(graphics, NO_MOUSE, NO_MOUSE, tick.getGameTimeDeltaTicks())));
  }
}
