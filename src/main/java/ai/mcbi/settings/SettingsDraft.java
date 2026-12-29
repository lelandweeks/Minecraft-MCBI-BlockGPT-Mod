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

  // World history was turned on outside the draft, and saved.
  public void takeJournalEnabled() {
    current = current.withJournalEnabled(true);
  }

  // The switch changes outside the screen when the player links or unlinks while it is open.
  public void takeWorldHistory(boolean isOn) {
    current = current.withWorldHistoryOn(isOn);
  }
}
