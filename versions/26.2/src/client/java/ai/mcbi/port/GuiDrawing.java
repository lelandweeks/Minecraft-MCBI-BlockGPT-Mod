package ai.mcbi.port;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

public final class GuiDrawing implements Drawing {
  private final GuiGraphicsExtractor graphics;
  private final int mouseX;
  private final int mouseY;
  private final float partialTick;

  public GuiDrawing(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
    this.graphics = graphics;
    this.mouseX = mouseX;
    this.mouseY = mouseY;
    this.partialTick = partialTick;
  }

  @Override
  public int width() {
    return graphics.guiWidth();
  }

  @Override
  public int height() {
    return graphics.guiHeight();
  }

  @Override
  public void fill(int left, int top, int right, int bottom, int color) {
    graphics.fill(left, top, right, bottom, color);
  }

  @Override
  public void picture(Identifier image, int left, int top, int right, int bottom) {
    graphics.blit(image, left, top, right, bottom, 0, 1, 0, 1);
  }

  @Override
  public void item(ItemStack item, int left, int top) {
    graphics.item(item, left, top);
  }

  @Override
  public void text(Font font, String text, int left, int top, int color, boolean hasShadow) {
    graphics.text(font, text, left, top, color, hasShadow);
  }

  @Override
  public void text(
      Font font, FormattedCharSequence text, int left, int top, int color, boolean hasShadow) {
    graphics.text(font, text, left, top, color, hasShadow);
  }

  @Override
  public void widget(AbstractWidget widget) {
    widget.extractRenderState(graphics, mouseX, mouseY, partialTick);
  }
}
