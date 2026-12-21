package ai.mcbi.journal;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

// Finds the containers the player places. No event says that a block was placed, so each click with
// a container in hand is checked again once the server has had time to refuse it. Client thread
// only.
final class PlacedContainers {
  // Chosen: longer than the lag of a server that is still playable.
  private static final Duration CONFIRM_AFTER = Duration.ofSeconds(2);

  private final List<Attempt> attempts = new ArrayList<>();

  void clicked(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
    final ItemStack held = player.getItemInHand(hand);
    if (!(held.getItem() instanceof BlockItem item)
        || !ContainerScreens.isContainer(
            ContainerOrigins.blockId(item.getBlock().defaultBlockState()))) {
      return;
    }
    final BlockPos pos = new BlockPlaceContext(player, hand, held, hit).getClickedPos();
    if (!isContainer(level, pos)) {
      attempts.add(new Attempt(level.dimension().identifier().toString(), pos, System.nanoTime()));
    }
  }

  void forgetWorld() {
    attempts.clear();
  }

  // Those placed long enough ago to be sure of.
  List<ContainerPlaced> takeConfirmed(Level level) {
    final long now = System.nanoTime();
    final List<Attempt> due =
        attempts.stream()
            .filter(attempt -> now - attempt.clickedAtNanos() >= CONFIRM_AFTER.toNanos())
            .toList();
    attempts.removeAll(due);
    return placed(due, level);
  }

  // All of them. For when the server has answered since, by opening a screen, or the player leaves.
  List<ContainerPlaced> takeAll(Level level) {
    final List<Attempt> all = List.copyOf(attempts);
    attempts.clear();
    return placed(all, level);
  }

  private static List<ContainerPlaced> placed(List<Attempt> attempts, Level level) {
    final String dimension = level.dimension().identifier().toString();
    final Instant now = Instant.now();
    return attempts.stream()
        .filter(
            attempt -> attempt.dimension().equals(dimension) && isContainer(level, attempt.pos()))
        .map(attempt -> new ContainerPlaced(now, attempt.place()))
        .toList();
  }

  private static boolean isContainer(Level level, BlockPos pos) {
    return ContainerScreens.isContainer(ContainerOrigins.blockId(level.getBlockState(pos)));
  }

  private record Attempt(String dimension, BlockPos pos, long clickedAtNanos) {
    private Place place() {
      return new Place(dimension, pos.getX(), pos.getY(), pos.getZ());
    }
  }
}
