package ai.mcbi.settings;

// The tabs of the mod's screen, in their order.
public enum ScreenTab {
  SETTINGS("mcbi.tab.settings"),
  WORLD("mcbi.tab.world"),
  PORTALS("mcbi.tab.portals");

  private final String nameKey;

  ScreenTab(String nameKey) {
    this.nameKey = nameKey;
  }

  public String nameKey() {
    return nameKey;
  }
}
