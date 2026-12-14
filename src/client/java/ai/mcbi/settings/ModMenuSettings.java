package ai.mcbi.settings;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

// Loaded only by Mod Menu, so the mod runs without it.
public final class ModMenuSettings implements ModMenuApi {
  @Override
  public ConfigScreenFactory<?> getModConfigScreenFactory() {
    return Settings::createForModMenu;
  }
}
