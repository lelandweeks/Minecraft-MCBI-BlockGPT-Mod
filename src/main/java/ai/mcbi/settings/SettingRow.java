package ai.mcbi.settings;

import ai.mcbi.config.Config;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.UnaryOperator;

// Keys are in assets/mcbi/lang/en_us.json.
public sealed interface SettingRow {
  String nameKey();

  // A setting in config/mcbi.json. Pressing its button changes the value in place.
  record Value(
      String nameKey,
      Optional<String> descriptionKey,
      Function<Config, String> valueKey,
      UnaryOperator<Config> press)
      implements SettingRow {}

  // A value that the server the player is on can hold at off. The button then shows offValueKey and
  // can't be pressed, and the value in config/mcbi.json stays as it is.
  record ServerValue(Value value, String offValueKey, String offDescriptionKey)
      implements SettingRow {
    @Override
    public String nameKey() {
      return value.nameKey();
    }
  }

  // Opens the game's Key Binds screen.
  record Keys(String nameKey, String descriptionKey, String buttonKey) implements SettingRow {}

  // Whether the open world is synced to mcbi.ai, and a button that deletes it there. Shown only
  // inside a world the mod keeps a journal of.
  record StoredWorld(String nameKey) implements SettingRow {}

  // Starts an empty history of the open server or Realm, apart from Done and Cancel. Shown only
  // there, while its history is open.
  record NewHistory(String nameKey, String descriptionKey, String buttonKey)
      implements SettingRow {}

  // The MCBI account. Its button signs in or out at once, apart from Done and Cancel.
  // descriptionKey and buttonKey are for a player signed out; signedInDescriptionKey takes the
  // handle.
  record Account(
      String nameKey,
      String descriptionKey,
      String buttonKey,
      String signedInDescriptionKey,
      String signedInButtonKey)
      implements SettingRow {}
}
