package ai.mcbi.mixin;

import ai.mcbi.journal.PlayerMovedByServer;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Fabric has no event for the server setting the player's position.
@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin {
  @Inject(method = "handleMovePlayer", at = @At("TAIL"))
  private void mcbi$movedByServer(ClientboundPlayerPositionPacket packet, CallbackInfo info) {
    PlayerMovedByServer.EVENT.invoker().moved();
  }
}
