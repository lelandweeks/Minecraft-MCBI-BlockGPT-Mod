package ai.mcbi.port;

import net.minecraft.core.HolderLookup;
import net.minecraft.data.registries.VanillaRegistries;

// The game's registries for tests, which differ between release lines. Needs Bootstrap.bootStrap.
public final class TestRegistries {
  private TestRegistries() {}

  public static HolderLookup.Provider load() {
    return VanillaRegistries.createLookup();
  }
}
