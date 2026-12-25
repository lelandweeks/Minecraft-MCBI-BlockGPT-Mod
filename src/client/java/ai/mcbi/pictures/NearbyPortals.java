package ai.mcbi.pictures;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

// Finds the nether portals around a block. Client thread only.
public final class NearbyPortals {
  // The player touches a portal from the block beside it.
  private static final int REACH = 1;

  private final Level level;
  private final BlockPos from;
  private final BlockPos to;
  private final Set<BlockPos> seen = new HashSet<>();
  private final List<PortalBox> portals = new ArrayList<>();

  private NearbyPortals(Level level, BlockPos center, int radius) {
    this.level = level;
    this.from = center.offset(-radius, -radius, -radius);
    this.to = center.offset(radius, radius, radius);
  }

  static List<PortalBox> find(Level level, BlockPos center, int radius) {
    final var nearby = new NearbyPortals(level, center, radius);
    for (int x = section(nearby.from.getX()); x <= section(nearby.to.getX()); x++) {
      for (int z = section(nearby.from.getZ()); z <= section(nearby.to.getZ()); z++) {
        nearby.searchChunk(level.getChunk(x, z));
      }
    }
    return nearby.portals;
  }

  // The portal a player at the block stands in, or beside when none is at the block itself. Empty
  // also while a chunk the portal can reach into is not loaded.
  public static Optional<PortalBox> touching(Level level, BlockPos player) {
    if (!isLoadedAround(level, player, player)) {
      return Optional.empty();
    }
    return Stream.of(0, REACH)
        .flatMap(radius -> find(level, player, radius).stream())
        .findFirst()
        .filter(portal ->
            isLoadedAround(
                level,
                new BlockPos(portal.minX(), portal.minY(), portal.minZ()),
                new BlockPos(portal.maxX(), portal.maxY(), portal.maxZ())));
  }

  private static boolean isLoadedAround(Level level, BlockPos lowest, BlockPos highest) {
    for (int x = section(lowest.getX() - REACH); x <= section(highest.getX() + REACH); x++) {
      for (int z = section(lowest.getZ() - REACH); z <= section(highest.getZ() + REACH); z++) {
        if (!level.getChunkSource().hasChunk(x, z)) {
          return false;
        }
      }
    }
    return true;
  }

  // Most sections hold no portal block, which the game knows without reading each block.
  private void searchChunk(LevelChunk chunk) {
    for (int index = 0; index < chunk.getSectionsCount(); index++) {
      final int y = chunk.getSectionYFromSectionIndex(index);
      if (y >= section(from.getY())
          && y <= section(to.getY())
          && chunk.getSection(index).maybeHas(NearbyPortals::isPortal)) {
        searchSection(SectionPos.of(chunk.getPos(), y));
      }
    }
  }

  private void searchSection(SectionPos section) {
    for (BlockPos block :
        BlockPos.betweenClosed(
            Math.max(section.minBlockX(), from.getX()),
            Math.max(section.minBlockY(), from.getY()),
            Math.max(section.minBlockZ(), from.getZ()),
            Math.min(section.maxBlockX(), to.getX()),
            Math.min(section.maxBlockY(), to.getY()),
            Math.min(section.maxBlockZ(), to.getZ()))) {
      if (isPortal(level.getBlockState(block)) && !seen.contains(block)) {
        portals.add(portalAt(block.immutable()));
      }
    }
  }

  // Every portal block joined to the first one, also outside the searched blocks.
  private PortalBox portalAt(BlockPos first) {
    BlockPos lowest = first;
    BlockPos highest = first;
    final Deque<BlockPos> open = new ArrayDeque<>(List.of(first));
    seen.add(first);
    while (!open.isEmpty()) {
      final BlockPos block = open.remove();
      lowest = BlockPos.min(lowest, block);
      highest = BlockPos.max(highest, block);
      open.addAll(unseenBeside(block));
    }
    return new PortalBox(
        level.dimension().identifier().toString(),
        lowest.getX(),
        lowest.getY(),
        lowest.getZ(),
        highest.getX(),
        highest.getY(),
        highest.getZ());
  }

  private List<BlockPos> unseenBeside(BlockPos block) {
    return Arrays.stream(Direction.values())
        .map(block::relative)
        .filter(beside -> isPortal(level.getBlockState(beside)) && seen.add(beside))
        .toList();
  }

  private static boolean isPortal(BlockState state) {
    return state.is(Blocks.NETHER_PORTAL);
  }

  private static int section(int block) {
    return SectionPos.blockToSectionCoord(block);
  }
}
