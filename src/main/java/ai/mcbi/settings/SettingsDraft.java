package ai.mcbi.settings;

import ai.mcbi.config.Config;

// The settings as changed on the screen and not saved yet. Done saves current(); Cancel and
// Escape drop the draft.
public final class SettingsDraft {
  private Config current;

  public SettingsDraft(Config start) {
    this.current = start;
  }

  public Config current() {
    return current;
  }

  public void press(SettingRow.Value row) {
    current = row.press().apply(current);
  }

  public void turnSharingOff() {
    current = current.withSharingWorldDetails(false);
  }
}
