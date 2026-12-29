package ai.mcbi.settings;

// The colors are those of the designs of the settings screen and its tabs.
record TextStyle(int color, boolean hasShadow) {
  static final TextStyle HEADING = new TextStyle(0xFFFFFFA0, true);
  static final TextStyle TITLE = new TextStyle(0xFFFFFFFF, true);
  static final TextStyle VALUE = new TextStyle(0xFFFFFFFF, true);
  static final TextStyle ABOUT = new TextStyle(0xFFD8D8D8, false);
  static final TextStyle LABEL = new TextStyle(0xFFD8D8D8, false);
  static final TextStyle DETAILS = new TextStyle(0xFFC8C8C8, false);
  static final TextStyle ADVICE = new TextStyle(0xFFFFD27A, false);
  static final TextStyle NOTE = new TextStyle(0xFFB4B4B4, false);
}
