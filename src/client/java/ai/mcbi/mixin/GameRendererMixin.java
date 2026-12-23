package ai.mcbi.mixin;

import ai.mcbi.pictures.WorldDrawn;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Fabric has no event between drawing the world and the hand, outside of a render pass.
@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
  @Inject(method = "renderItemInHand", at = @At("HEAD"))
  private void mcbi$worldDrawn(CallbackInfo info) {
    WorldDrawn.EVENT.invoker().drawn();
  }
}
