package ai.mcbi.structures;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

// A line for the structure stack's corner. Each of texts starts a row of its own.
public record CornerLine(List<String> texts, Optional<ItemStack> icon, int color) {
  public static final int WHITE = 0xFFFFFFFF;
  // The designs'.
  public static final int GRAY = 0xFFA8A8A8;

  public CornerLine {
    texts = List.copyOf(texts);
  }

  // Empty for an item the player's version of the game lacks.
  public static Optional<ItemStack> icon(String itemId) {
    return BuiltInRegistries.ITEM.getOptional(Identifier.parse(itemId)).map(ItemStack::new);
  }
}
