package ai.mcbi.settings;

import ai.mcbi.port.Drawing;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;

// A line the player only reads.
abstract class PageLine extends SettingsColumn.Line {
  private static final int MARK_WIDTH = 1;
  private static final int MARK_COLOR = 0xFFFFFFFF;

  private BooleanSupplier isMarked = () -> false;

  // While marked holds, a line down the left side shows that the page has the focus.
  final void markWhen(BooleanSupplier marked) {
    isMarked = marked;
  }

  @Override
  protected final void draw(Drawing drawing) {
    if (isMarked.getAsBoolean()) {
      drawing.fill(getX(), getY(), getX() + MARK_WIDTH, getY() + getHeight(), MARK_COLOR);
    }
    drawText(drawing);
  }

  protected abstract void drawText(Drawing drawing);

  @Override
  public List<? extends GuiEventListener> children() {
    return List.of();
  }

  @Override
  public List<? extends NarratableEntry> narratables() {
    return List.of();
  }
}
