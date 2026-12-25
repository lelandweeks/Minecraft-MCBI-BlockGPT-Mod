package ai.mcbi.journal;

import ai.mcbi.pictures.NearbyPortals;
import ai.mcbi.pictures.PortalBox;
import java.time.Instant;
import java.util.Optional;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;

// Follows a trip through a nether portal until the portal it ends at has loaded. Client thread
// only.
final class TripFollower {
  // Chosen: the chunks around the player took up to 15 ticks, and a slow server gets more.
  private static final int LONGEST_WAIT_TICKS = 5 * 20;

  private Optional<Place> from = Optional.empty();
  // Where the player first stood in the new dimension.
  private Optional<BlockPos> arrival = Optional.empty();
  private Optional<Place> to = Optional.empty();
  private int ticksWaited;

  void forgetWorld() {
    from = Optional.empty();
    arrival = Optional.empty();
    to = Optional.empty();
    ticksWaited = 0;
  }

  // The game leaves the old player in the level it left, with that level's chunks.
  void leave(LocalPlayer oldPlayer) {
    forgetWorld();
    from =
        portal(oldPlayer, oldPlayer.blockPosition())
            .or(() -> Optional.of(place(oldPlayer, oldPlayer.blockPosition())));
  }

  // Every tick in the new dimension. The trip, once its portal has loaded or has taken too long.
  Optional<PortalTrip> arrive(LocalPlayer player) {
    if (from.isEmpty()) {
      return Optional.empty();
    }
    final BlockPos stoodAt = arrival.orElseGet(player::blockPosition);
    arrival = Optional.of(stoodAt);
    final Optional<Place> portal = portal(player, stoodAt);
    to = portal.or(() -> Optional.of(place(player, stoodAt)));
    ticksWaited++;
    return portal.isPresent() || ticksWaited >= LONGEST_WAIT_TICKS ? finish() : Optional.empty();
  }

  // Ends the wait. Empty when the player has not arrived.
  Optional<PortalTrip> finish() {
    final Optional<PortalTrip> trip =
        from.flatMap(start -> to.map(end -> new PortalTrip(Instant.now(), start, end)));
    forgetWorld();
    return trip;
  }

  private static Optional<Place> portal(LocalPlayer player, BlockPos position) {
    return NearbyPortals.touching(player.level(), position).map(PortalBox::middle);
  }

  private static Place place(LocalPlayer player, BlockPos position) {
    return JournalRecorder.place(player.level().dimension(), position);
  }
}
