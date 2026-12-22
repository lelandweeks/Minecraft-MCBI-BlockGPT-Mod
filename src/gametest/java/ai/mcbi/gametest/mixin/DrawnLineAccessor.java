package ai.mcbi.gametest.mixin;

import java.util.Optional;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// A mixin because the record is private to the structure stack.
@Mixin(targets = "ai.mcbi.structures.StructureStack$DrawnLine", remap = false)
public interface DrawnLineAccessor {
  @Accessor("name")
  String mcbi$name();

  @Accessor("icon")
  Optional<ItemStack> mcbi$icon();
}
