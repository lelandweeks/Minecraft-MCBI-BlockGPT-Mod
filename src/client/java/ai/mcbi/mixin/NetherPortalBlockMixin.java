package ai.mcbi.mixin;

import ai.mcbi.portals.PortalMade;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Fabric's event for a player changing dimension does not say whether the game made the portal.
@Mixin(NetherPortalBlock.class)
abstract class NetherPortalBlockMixin {
  // The method's first Optional.get takes a portal that was already there, its second a new one.
  // Matched whole and not required, so an update that changes the method costs only the chat line.
  @Inject(
      method =
          "getExitPortal(Lnet/minecraft/server/level/ServerLevel;"
              + "Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/BlockPos;"
              + "Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/level/border/WorldBorder;)"
              + "Lnet/minecraft/world/level/portal/TeleportTransition;",
      at =
          @At(
              value = "INVOKE",
              target = "Ljava/util/Optional;get()Ljava/lang/Object;",
              ordinal = 1,
              remap = false),
      require = 0)
  private void mcbi$portalMade(
      ServerLevel level,
      Entity entity,
      BlockPos entrance,
      BlockPos exit,
      boolean isToNether,
      WorldBorder border,
      CallbackInfoReturnable<TeleportTransition> info) {
    PortalMade.EVENT.invoker().made(level, entity);
  }
}
