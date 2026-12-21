package ai.mcbi.mixin;

import net.minecraft.client.multiplayer.chat.report.ReportEnvironment;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// No Fabric event gives a Realm's id, and the game keeps it only in this private field.
@Mixin(ReportingContext.class)
public interface ReportingContextAccessor {
  @Accessor("environment")
  ReportEnvironment mcbi$environment();
}
