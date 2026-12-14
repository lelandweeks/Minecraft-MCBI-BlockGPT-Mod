package ai.mcbi.settings;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.util.FormattedCharSequence;

// Draws headings, counts lines and rows; the settings come from SettingsList.
final class SettingsColumn extends ContainerObjectSelectionList<SettingsColumn.Line> {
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

  // rowWidth is the width lines draw in. The game scrolls half of scrollStepHeight for each mouse
  // wheel step.
  record ColumnSize(int width, int height, int top, int rowWidth, int scrollStepHeight) {}

  // The game's list needs its entries to extend its own Entry class.
  abstract static class Line extends ContainerObjectSelectionList.Entry<Line> {}

  // A heading or a counts line, already wrapped. topSpace is blank space above the text.
  static final class TextLine extends Line {
    private final Font font;
    private final List<FormattedCharSequence> text;
    private final TextStyle style;
    private final int topSpace;

    TextLine(Font font, List<FormattedCharSequence> text, TextStyle style, int topSpace) {
      this.font = font;
      this.text = List.copyOf(text);
      this.style = style;
      this.topSpace = topSpace;
    }

    @Override
    public void extractContent(GuiGraphicsExtractor graphics, boolean isHovered) {
      final int top = getContentY() + topSpace;
      for (int i = 0; i < text.size(); i++) {
        graphics.text(
            font,
            text.get(i),
            getContentX(),
            top + i * font.lineHeight,
            style.color(),
            style.hasShadow());
      }
    }

    @Override
    public List<? extends GuiEventListener> children() {
      return List.of();
    }

    @Override
    public List<? extends NarratableEntry> narratables() {
      return List.of();
    }
  }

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
    public void extractContent(GuiGraphicsExtractor graphics, boolean isHovered) {
      final int left = getContentX();
      final int top = getContentY();
      final int nameHeight = text.name().size() * font.lineHeight;
      final int textHeight =
          nameHeight + style.nameToDescriptionGap() + text.description().size() * font.lineHeight;
      final int textTop = top + (style.bodyHeight() - textHeight) / 2;
      drawLines(graphics, text.name(), left, textTop, style.nameColor(), true);
      drawLines(
          graphics,
          text.description(),
          left,
          textTop + nameHeight + style.nameToDescriptionGap(),
          style.descriptionColor(),
          false);
      button.setX(left + getContentWidth() - button.getWidth());
      button.setY(top + (style.bodyHeight() - button.getHeight()) / 2);
      button.extractRenderState(graphics);
    }

    @Override
    public List<? extends GuiEventListener> children() {
      return List.of(button);
    }

    private void drawLines(
        GuiGraphicsExtractor graphics,
        List<FormattedCharSequence> lines,
        int left,
        int top,
        int color,
        boolean hasShadow) {
      for (int i = 0; i < lines.size(); i++) {
        graphics.text(font, lines.get(i), left, top + i * font.lineHeight, color, hasShadow);
      }
    }

    @Override
    public List<? extends NarratableEntry> narratables() {
      return List.of(button);
    }
  }

  record TextStyle(int color, boolean hasShadow) {}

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
