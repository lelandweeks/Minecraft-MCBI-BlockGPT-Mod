package ai.mcbi.journal;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

final class RemovedContainers {
  private RemovedContainers() {}

  // Client thread only. The places of each remembered container seen to be gone; a double chest
  // counts as gone when either half is, since its record no longer fits.
  static List<List<Place>> find(Level level, LocalPlayer player, List<List<Place>> containers) {
    final String dimension = level.dimension().identifier().toString();
    final List<List<Place>> gone = new ArrayList<>();
    for (List<Place> places : containers) {
      if (places.stream().anyMatch(place -> isGone(level, player, dimension, place))) {
        gone.add(places);
      }
    }
    return gone;
  }

  private static boolean isGone(Level level, LocalPlayer player, String dimension, Place place) {
    final var pos = new BlockPos(place.x(), place.y(), place.z());
    if (!place.dimension().equals(dimension) || !level.isLoaded(pos)) {
      return false;
    }
    return ContainerRemoval.isGone(view(level, player, pos));
  }

  private static PlaceView view(Level level, LocalPlayer player, BlockPos pos) {
    boolean hasOpenNeighbor = false;
    for (Direction side : Direction.values()) {
      hasOpenNeighbor |= !level.getBlockState(pos.relative(side)).canOcclude();
    }
    return new PlaceView(
        Math.sqrt(player.distanceToSqr(Vec3.atCenterOf(pos))),
        level.getBlockEntity(pos) instanceof Container,
        level.getBlockState(pos).canOcclude(),
        hasOpenNeighbor);
  }
}
