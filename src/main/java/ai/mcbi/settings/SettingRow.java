package ai.mcbi.settings;

import ai.mcbi.config.Config;
import java.util.function.Function;
import java.util.function.UnaryOperator;

// Keys are in assets/mcbi/lang/en_us.json.
public sealed interface SettingRow {
  String nameKey();

  String descriptionKey();

  // A setting in config/mcbi.json. Pressing its button changes the value in place.
  record Value(
      String nameKey,
      String descriptionKey,
      Function<Config, String> valueKey,
      UnaryOperator<Config> press)
      implements SettingRow {}

  // Opens the game's Key Binds screen.
  record Keys(String nameKey, String descriptionKey, String buttonKey) implements SettingRow {}
}
