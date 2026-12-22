package ai.mcbi.gametest;

import ai.mcbi.gametest.mixin.DrawnLineAccessor;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

// The lines the structure stack draws. Client thread only.
public final class DrawnStack {
  // Static because the game makes the stack once at startup, before any test runs.
  private static Supplier<List<?>> source = List::of;

  private DrawnStack() {}

  public static void follow(Supplier<List<?>> lines) {
    source = lines;
  }

  // Top to bottom.
  static List<Line> lines() {
    return source.get().stream()
        .map(DrawnLineAccessor.class::cast)
        .map(
            line -> new Line(line.mcbi$name(), line.mcbi$icon().map(DrawnStack::itemId).orElse("")))
        .toList();
  }

  private static String itemId(ItemStack icon) {
    return BuiltInRegistries.ITEM.getKey(icon.getItem()).toString();
  }

  // icon is an item's id, and empty for a line without one.
  record Line(String name, String icon) {}
}
