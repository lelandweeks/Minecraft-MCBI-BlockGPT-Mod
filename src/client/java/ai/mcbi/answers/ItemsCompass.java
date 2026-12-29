package ai.mcbi.answers;

import ai.mcbi.Mcbi;
import ai.mcbi.journal.Place;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.LodestoneTracker;

// The game's recovery compass, pointing at a place of the mod's choice.
final class ItemsCompass {
  // assets/mcbi/items/items_compass.json is the game's recovery_compass.json, but its needle
  // points at the stack's lodestone and not at the player's last death.
  private static final Identifier MODEL =
      Identifier.fromNamespaceAndPath(Mcbi.MOD_ID, "items_compass");

  private ItemsCompass() {}

  static ItemStack pointingAt(Place place) {
    final var dimension =
        ResourceKey.create(Registries.DIMENSION, Identifier.parse(place.dimension()));
    final var position = GlobalPos.of(dimension, new BlockPos(place.x(), place.y(), place.z()));
    final var compass = new ItemStack(Items.RECOVERY_COMPASS);
    compass.set(DataComponents.ITEM_MODEL, MODEL);
    compass.set(
        DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.of(position), false));
    return compass;
  }
}
