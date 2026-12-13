package ai.mcbi.journal;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.PlayerEnderChestContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;

final class ContainerOrigins {
  // The player reaches only a few blocks, so an opened chest is in their chunk or one beside it.
  private static final int SEARCH_RADIUS_CHUNKS = 1;

  private ContainerOrigins() {}

  // Server thread only. Empty when the open menu is not that screen's, or is not a block's.
  static Optional<ContainerOrigin> fromServer(
      IntegratedServer server, UUID playerId, int containerId) {
    final ServerPlayer player = server.getPlayerList().getPlayer(playerId);
    if (player == null || player.containerMenu.containerId != containerId) {
      return Optional.empty();
    }
    final Optional<Container> container = blockSide(player.containerMenu);
    if (container.isEmpty()) {
      return Optional.empty();
    }
    return switch (container.get()) {
      case PlayerEnderChestContainer enderChest -> Optional.of(new ContainerOrigin.EnderChest());
      case BlockEntity blockEntity -> Optional.of(placed(blockEntity));
      case CompoundContainer doubleChest ->
          half(player.level(), player.chunkPosition(), doubleChest).map(ContainerOrigins::placed);
      default -> Optional.empty();
    };
  }

  // Empty for a screen the journal does not record; Unplaced when the click does not fit it.
  static Optional<ContainerOrigin> fromClick(
      String screenId, Optional<ContainerOrigin.Placed> clicked) {
    if (!ContainerScreens.isRecorded(screenId)) {
      return Optional.empty();
    }
    final Optional<ContainerOrigin.Placed> fitting =
        clicked.filter(block -> ContainerScreens.fits(screenId, block.blockId()));
    if (fitting.isEmpty()) {
      return Optional.of(new ContainerOrigin.Unplaced());
    }
    if (ContainerScreens.ENDER_CHEST.equals(fitting.get().blockId())) {
      return Optional.of(new ContainerOrigin.EnderChest());
    }
    return Optional.of(fitting.get());
  }

  // One place, or both halves of a double chest, read from the chest's own joined state.
  static List<Place> places(ResourceKey<Level> dimension, BlockPos pos, BlockState state) {
    final var place =
        new Place(dimension.identifier().toString(), pos.getX(), pos.getY(), pos.getZ());
    if (!state.hasProperty(ChestBlock.TYPE)
        || state.getValue(ChestBlock.TYPE) == ChestType.SINGLE) {
      return List.of(place);
    }
    final Direction otherHalf = ChestBlock.getConnectedDirection(state);
    return ContainerPlaces.doubleChest(place, otherHalf.getStepX(), otherHalf.getStepZ());
  }

  static String blockId(BlockState state) {
    return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
  }

  private static Optional<Container> blockSide(AbstractContainerMenu menu) {
    for (Slot slot : menu.slots) {
      if (!(slot.container instanceof Inventory)) {
        return Optional.of(slot.container);
      }
    }
    return Optional.empty();
  }

  private static ContainerOrigin placed(BlockEntity blockEntity) {
    final BlockState state = blockEntity.getBlockState();
    return new ContainerOrigin.Placed(
        places(blockEntity.getLevel().dimension(), blockEntity.getBlockPos(), state),
        blockId(state));
  }

  // The double chest's container does not say which blocks it joins, so its halves are found by
  // asking it whether it holds each chest near the player.
  private static Optional<BlockEntity> half(
      ServerLevel level, ChunkPos center, CompoundContainer doubleChest) {
    for (ChunkPos chunk : ChunkPos.rangeClosed(center, SEARCH_RADIUS_CHUNKS).toList()) {
      final Optional<BlockEntity> half =
          halfIn(level.getChunkSource().getChunkNow(chunk.x(), chunk.z()), doubleChest);
      if (half.isPresent()) {
        return half;
      }
    }
    return Optional.empty();
  }

  private static Optional<BlockEntity> halfIn(LevelChunk chunk, CompoundContainer doubleChest) {
    if (chunk == null) {
      return Optional.empty();
    }
    return chunk.getBlockEntities().values().stream()
        .filter(blockEntity ->
            blockEntity instanceof Container container && doubleChest.contains(container))
        .findFirst();
  }
}
