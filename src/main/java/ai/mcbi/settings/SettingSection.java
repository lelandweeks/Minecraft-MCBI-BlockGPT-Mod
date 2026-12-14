package ai.mcbi.settings;

import java.util.List;

// headingKey is in assets/mcbi/lang/en_us.json.
public record SettingSection(String headingKey, boolean showsWorldCounts, List<SettingRow> rows) {
  public SettingSection {
    rows = List.copyOf(rows);
  }
}
