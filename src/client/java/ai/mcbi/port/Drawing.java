package ai.mcbi.port;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

// What the mod draws with, in GUI units. Each release line wraps its own graphics type in it.
public interface Drawing {
  int width();

  int height();

  // right and bottom are just past the filled part. color is 0xAARRGGBB.
  void fill(int left, int top, int right, int bottom, int color);

  // The whole image, stretched to these edges.
  void picture(Identifier image, int left, int top, int right, int bottom);

  void item(ItemStack item, int left, int top);

  void text(Font font, String text, int left, int top, int color, boolean hasShadow);

  void text(Font font, FormattedCharSequence text, int left, int top, int color, boolean hasShadow);

  void widget(AbstractWidget widget);
}
