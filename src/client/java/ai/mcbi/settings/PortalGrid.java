package ai.mcbi.settings;

// The three columns of the Portals tab: the Overworld side, how the two sides link, the Nether
// side. Only a wide window has room for pictures.
record PortalGrid(int sideWidth, int middleWidth, int gap, boolean hasPictures) {
  // The widths and gaps are the designs', for a wide window and for the smallest.
  private static final int WIDE = 340;
  // The design's 55 is too narrow for "both ways" in the game's font.
  private static final int WIDE_MIDDLE = 60;
  private static final int WIDE_GAP = 5;
  // The design's 62 is too narrow for "both ways" in the game's font.
  private static final int NARROW_MIDDLE = 72;
  private static final int NARROW_GAP = 3;

  static PortalGrid across(int width) {
    final boolean isWide = width >= WIDE;
    final int middle = isWide ? WIDE_MIDDLE : NARROW_MIDDLE;
    final int gap = isWide ? WIDE_GAP : NARROW_GAP;
    return new PortalGrid((width - middle - 2 * gap) / 2, middle, gap, isWide);
  }

  int middleLeft() {
    return sideWidth + gap;
  }

  int netherLeft() {
    return middleLeft() + middleWidth + gap;
  }
}
