package ai.mcbi.port;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;

// An entry of a ContainerObjectSelectionList that draws through Drawing.
public abstract class ListEntry<E extends ListEntry<E>>
    extends ContainerObjectSelectionList.Entry<E> {
  protected abstract void draw(Drawing drawing);

  @Override
  public final void extractContent(
      GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean isHovered, float partialTick) {
    draw(new GuiDrawing(graphics, mouseX, mouseY, partialTick));
  }
}
