package ai.mcbi.journal;

import ai.mcbi.port.ClientGameCalls;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;

// Reads a villager's trades when the player opens its screen. The screen does not say whose it is,
// so it is matched to the villager clicked before it. Client thread only.
final class VillagerScreens {
  // Chosen: as for containers, a server opens the screen within a few ticks; 2 s allows lag.
  private static final Duration CLICK_TO_SCREEN_MAX = Duration.ofSeconds(2);

  private final List<Click> clicks = new ArrayList<>();
  // The menu last looked at. Each opening of a screen has a menu of its own.
  private Optional<MerchantMenu> seenMenu = Optional.empty();
  // The villagers and wandering traders seenMenu can belong to, until its trades have arrived.
  private Set<AbstractVillager> candidates = Set.of();

  void entityClicked(Entity entity) {
    if (entity instanceof AbstractVillager trader) {
      clicks.add(new Click(trader, System.nanoTime()));
    } else {
      clicks.clear();
    }
  }

  // The player clicked a block or sent a command, since either can open another screen.
  void forgetClicks() {
    clicks.clear();
  }

  void forgetWorld() {
    clicks.clear();
    seenMenu = Optional.empty();
    candidates = Set.of();
  }

  // The trades of a villager whose screen has opened, once for each opening. They arrive in a
  // message after the one that opens the screen.
  Optional<VillagerTrades> tick(Player player) {
    if (!(player.containerMenu instanceof MerchantMenu menu)) {
      seenMenu = Optional.empty();
      candidates = Set.of();
      return Optional.empty();
    }
    if (!seenMenu.equals(Optional.of(menu))) {
      seenMenu = Optional.of(menu);
      candidates =
          clicks.stream()
              .filter(Click::isRecent)
              .map(Click::trader)
              .collect(Collectors.toUnmodifiableSet());
      clicks.clear();
    }
    if (candidates.isEmpty() || menu.getOffers().isEmpty()) {
      return Optional.empty();
    }
    final Optional<AbstractVillager> owner = findOwner(menu);
    candidates = Set.of();
    if (owner.orElse(null) instanceof Villager villager
        && TradeOffers.isRecorded(villager.getType())) {
      return Optional.of(trades(villager, TradeOffers.read(menu.getOffers())));
    }
    return Optional.empty();
  }

  // Of several clicked before the screen came, the one with its title and level. Empty
  // when that fits none or more than one.
  private Optional<AbstractVillager> findOwner(MerchantMenu menu) {
    if (candidates.size() == 1) {
      return Optional.of(candidates.iterator().next());
    }
    final String title =
        ClientGameCalls.screen().map(screen -> screen.getTitle().getString()).orElse("");
    final List<AbstractVillager> fitting =
        candidates.stream()
            .filter(trader -> trader.getDisplayName().getString().equals(title))
            .filter(trader -> hasLevel(trader, menu.getTraderLevel()))
            .toList();
    return fitting.size() == 1 ? Optional.of(fitting.getFirst()) : Optional.empty();
  }

  // A wandering trader has no level.
  private static boolean hasLevel(AbstractVillager trader, int level) {
    return !(trader instanceof Villager villager) || villager.getVillagerData().level() == level;
  }

  private static VillagerTrades trades(Villager villager, List<TradeOffer> offers) {
    final BlockPos pos = villager.blockPosition();
    return new VillagerTrades(
        Instant.now(),
        villager.getUUID().toString(),
        villager.getVillagerData().profession().getRegisteredName(),
        villager.getVillagerData().level(),
        new Place(
            villager.level().dimension().identifier().toString(),
            pos.getX(),
            pos.getY(),
            pos.getZ()),
        offers);
  }

  private record Click(AbstractVillager trader, long clickedAtNanos) {
    private boolean isRecent() {
      return System.nanoTime() - clickedAtNanos <= CLICK_TO_SCREEN_MAX.toNanos();
    }
  }
}
