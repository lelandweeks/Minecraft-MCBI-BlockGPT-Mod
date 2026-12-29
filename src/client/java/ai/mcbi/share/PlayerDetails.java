package ai.mcbi.share;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;

public final class PlayerDetails {
  private PlayerDetails() {}

  // Without the ender chest, which only the journal's thread knows. Client thread only.
  public static WorldDetails read(LocalPlayer player) {
    final Level level = player.level();
    return new WorldDetails(
        SharedConstants.getCurrentVersion().name(),
        dimensionType(level),
        player.blockPosition(),
        biome(level, player.blockPosition()),
        ItemCounts.itemId(player.getMainHandItem()),
        ItemCounts.addUp(stacks(player.getInventory())),
        Optional.empty());
  }

  // Sent in place of the dimension's own id, which on some servers is the world's name.
  public static String dimensionType(Level level) {
    return level.dimensionTypeRegistration().getRegisteredName();
  }

  // Empty while the player's chunk is loading, when the game answers plains for any place.
  private static Optional<String> biome(Level level, BlockPos position) {
    final ChunkAccess chunk =
        level
            .getChunkSource()
            .getChunk(
                SectionPos.blockToSectionCoord(position.getX()),
                SectionPos.blockToSectionCoord(position.getZ()),
                ChunkStatus.FULL,
                false);
    return chunk == null
        ? Optional.empty()
        : level.getBiome(position).unwrapKey().map(key -> key.identifier().toString());
  }

  // The hotbar, the rest of the inventory, the armor and the offhand, whose slot is the last.
  private static List<ItemStack> stacks(Inventory inventory) {
    final List<ItemStack> stacks = new ArrayList<>();
    for (int slot = 0; slot <= Inventory.SLOT_OFFHAND; slot++) {
      stacks.add(inventory.getItem(slot));
    }
    return stacks;
  }
}
