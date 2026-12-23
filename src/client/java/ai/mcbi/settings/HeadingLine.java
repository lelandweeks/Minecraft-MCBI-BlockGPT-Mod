package ai.mcbi.settings;

import ai.mcbi.port.Drawing;

// A section's heading on the Settings tab, with blank space above it.
final class HeadingLine extends PageLine {
  private final WrappedText text;
  private final int spaceAbove;

  HeadingLine(WrappedText text, int spaceAbove) {
    this.text = text;
    this.spaceAbove = spaceAbove;
  }

  @Override
  protected void drawText(Drawing drawing) {
    text.drawLeft(drawing, getContentX(), getContentY() + spaceAbove, TextStyle.HEADING);
  }
}
