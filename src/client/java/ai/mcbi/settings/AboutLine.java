package ai.mcbi.settings;

import ai.mcbi.port.Drawing;

// The first line of the World history and Portals tabs.
final class AboutLine extends PageLine {
  // The spaces are the design's, without the list's own 4 units of top padding.
  private static final int SPACE_ABOVE = 3;
  private static final int SPACE_BELOW = 6;

  private final WrappedText text;

  AboutLine(WrappedText text) {
    this.text = text;
  }

  int height() {
    return SPACE_ABOVE + text.height() + SPACE_BELOW;
  }

  @Override
  protected void drawText(Drawing drawing) {
    text.drawLeft(drawing, getContentX(), getContentY() + SPACE_ABOVE, TextStyle.ABOUT);
  }
}
