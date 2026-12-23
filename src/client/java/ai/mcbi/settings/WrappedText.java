package ai.mcbi.settings;

import ai.mcbi.port.Drawing;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

// Text split over as many lines as it needs at one width, so none of it is cut off.
record WrappedText(Font font, List<FormattedCharSequence> lines) {
  WrappedText {
    lines = List.copyOf(lines);
  }

  static WrappedText of(Font font, Component text, int width) {
    return new WrappedText(font, font.split(text, width));
  }

  int height() {
    return lines.size() * font.lineHeight;
  }

  void drawLeft(Drawing drawing, int left, int top, TextStyle style) {
    for (int i = 0; i < lines.size(); i++) {
      draw(drawing, i, left, top, style);
    }
  }

  void drawRight(Drawing drawing, int right, int top, TextStyle style) {
    for (int i = 0; i < lines.size(); i++) {
      draw(drawing, i, right - font.width(lines.get(i)), top, style);
    }
  }

  void drawCentered(Drawing drawing, int center, int top, TextStyle style) {
    for (int i = 0; i < lines.size(); i++) {
      draw(drawing, i, center - font.width(lines.get(i)) / 2, top, style);
    }
  }

  private void draw(Drawing drawing, int line, int left, int top, TextStyle style) {
    drawing.text(
        font,
        lines.get(line),
        left,
        top + line * font.lineHeight,
        style.color(),
        style.hasShadow());
  }
}
