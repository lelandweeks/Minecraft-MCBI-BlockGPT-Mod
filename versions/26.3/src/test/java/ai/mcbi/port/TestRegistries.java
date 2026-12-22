package ai.mcbi.port;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;

// The game's registries for tests, which differ between release lines. Needs Bootstrap.bootStrap.
public final class TestRegistries {
  private TestRegistries() {}

  public static HolderLookup.Provider load() {
    final HolderLookup.Provider registries = VanillaRegistries.createWorldLookup();
    // Item components are bound once registries load, as the game does when a world starts.
    BuiltInRegistries.DATA_COMPONENT_INITIALIZERS
        .build(registries)
        .forEach(DataComponentInitializers.PendingComponents::apply);
    return registries;
  }
}
