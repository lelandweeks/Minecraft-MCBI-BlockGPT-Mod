package ai.mcbi.gametest.mixin;

import ai.mcbi.gametest.DrawnStack;
import ai.mcbi.structures.DrawnLine;
import ai.mcbi.structures.StructureStack;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A mixin because no event tells what the stack draws, and the mod gives out neither it nor its
// lines.
@Mixin(value = StructureStack.class, remap = false)
abstract class StructureStackMixin {
  @Shadow private List<DrawnLine> lines;

  @Inject(method = "register", at = @At("TAIL"))
  private void mcbi$follow(CallbackInfo callback) {
    DrawnStack.follow(() -> lines);
  }
}
