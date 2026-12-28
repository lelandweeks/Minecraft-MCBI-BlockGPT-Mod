package ai.mcbi.settings;

import ai.mcbi.journal.Place;
import ai.mcbi.port.Drawing;
import ai.mcbi.port.ListEntry;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.util.FormattedCharSequence;

// The scrolling list each tab of the screen is made of.
class SettingsColumn extends ContainerObjectSelectionList<SettingsColumn.Line> {
  private final int rowWidth;

  SettingsColumn(Minecraft minecraft, ColumnSize size) {
    super(minecraft, size.width(), size.height(), size.top(), size.scrollStepHeight());
    this.rowWidth = size.rowWidth();
  }

  // The game insets each line's content by CONTENT_PADDING on both sides.
  @Override
  public int getRowWidth() {
    return rowWidth + 2 * Line.CONTENT_PADDING;
  }

  void addLine(Line line, int height) {
    addEntry(line, height);
  }

  // The portal whose row on the Portals tab has the focus.
  Optional<Place> focusedPortal() {
    return getFocused() instanceof PortalRowLine row && row.getFocused() != null
        ? Optional.of(row.portal())
        : Optional.empty();
  }

  // Focuses the star of the portal's row, wherever the row is now.
  void focusPortal(Place portal) {
    for (Line line : children()) {
      if (line instanceof PortalRowLine row && row.portal().equals(portal)) {
        setFocused(row);
        row.setFocused(row.children().getFirst());
      }
    }
  }

  // rowWidth is the width lines draw in. The game scrolls half of scrollStepHeight for each mouse
  // wheel step.
  record ColumnSize(int width, int height, int top, int rowWidth, int scrollStepHeight) {}

  // The game's list needs its entries to extend its own Entry class.
  abstract static class Line extends ListEntry<Line> {}

  // The text block and the button are each centered on bodyHeight.
  static final class RowLine extends Line {
    private final Font font;
    private final RowText text;
    private final Button button;
    private final RowStyle style;

    RowLine(Font font, RowText text, Button button, RowStyle style) {
      this.font = font;
      this.text = text;
      this.button = button;
      this.style = style;
    }

    @Override
    protected void draw(Drawing drawing) {
      final int left = getContentX();
      final int top = getContentY();
      final int nameHeight = text.name().size() * font.lineHeight;
      final int textHeight =
          nameHeight + style.nameToDescriptionGap() + text.description().size() * font.lineHeight;
      final int textTop = top + (style.bodyHeight() - textHeight) / 2;
      drawLines(drawing, text.name(), left, textTop, style.nameColor(), true);
      drawLines(
          drawing,
          text.description(),
          left,
          textTop + nameHeight + style.nameToDescriptionGap(),
          style.descriptionColor(),
          false);
      button.setX(left + getContentWidth() - button.getWidth());
      button.setY(top + (style.bodyHeight() - button.getHeight()) / 2);
      drawing.widget(button);
    }

    @Override
    public List<? extends GuiEventListener> children() {
      return List.of(button);
    }

    private void drawLines(
        Drawing drawing,
        List<FormattedCharSequence> lines,
        int left,
        int top,
        int color,
        boolean hasShadow) {
      for (int i = 0; i < lines.size(); i++) {
        drawing.text(font, lines.get(i), left, top + i * font.lineHeight, color, hasShadow);
      }
    }

    @Override
    public List<? extends NarratableEntry> narratables() {
      return List.of(button);
    }
  }

  // Both are already wrapped.
  record RowText(List<FormattedCharSequence> name, List<FormattedCharSequence> description) {
    RowText {
      name = List.copyOf(name);
      description = List.copyOf(description);
    }
  }

  // bodyHeight is the row's height without the space below it.
  record RowStyle(int nameColor, int descriptionColor, int nameToDescriptionGap, int bodyHeight) {}
}
