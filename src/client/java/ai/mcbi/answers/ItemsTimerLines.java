package ai.mcbi.answers;

import ai.mcbi.access.FeatureAccess;
import ai.mcbi.config.ConfigState;
import ai.mcbi.structures.CornerLine;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;

// The lines that count down the time dropped items have left, for the structure stack's corner.
// Client thread only.
public final class ItemsTimerLines {
  // At most one look at the items a second; the client ticks 20 times a second.
  private static final int LOOK_INTERVAL_TICKS = 20;

  private final ConfigState config;
  private final FeatureAccess access;
  private final DroppedItems droppedItems;
  // The game that was asked last. A look at one that closes may never reply.
  private Optional<IntegratedServer> server = Optional.empty();
  private boolean isLooking;
  private int ticksSinceLook = LOOK_INTERVAL_TICKS;
  private List<CornerLine> lines = List.of();

  public ItemsTimerLines(ConfigState config, FeatureAccess access, DroppedItems droppedItems) {
    this.config = config;
    this.access = access;
    this.droppedItems = droppedItems;
  }

  public void register() {
    ClientTickEvents.END_CLIENT_TICK.register(this::tick);
  }

  public List<CornerLine> lines() {
    return lines;
  }

  private void tick(Minecraft minecraft) {
    final Optional<IntegratedServer> current =
        Optional.ofNullable(minecraft.getSingleplayerServer())
            .filter(open -> minecraft.level != null && isShown());
    if (!current.equals(server)) {
      server = current;
      isLooking = false;
      ticksSinceLook = LOOK_INTERVAL_TICKS;
      lines = List.of();
    }
    // No item gets older while the game is paused.
    if (server.isEmpty() || minecraft.isPaused()) {
      return;
    }
    ticksSinceLook++;
    if (ticksSinceLook >= LOOK_INTERVAL_TICKS && !isLooking) {
      isLooking = true;
      ticksSinceLook = 0;
      droppedItems
          .timers()
          .thenAccept(timers -> minecraft.execute(() -> looked(minecraft, current, timers)));
    }
  }

  // As the line in chat, which comes with world history.
  private boolean isShown() {
    return config.current().isDeathLineShown()
        && config.current().isJournalEnabled()
        && access.isAllowed();
  }

  private void looked(
      Minecraft minecraft, Optional<IntegratedServer> asked, List<ItemsTimer> timers) {
    if (!asked.equals(server) || minecraft.level == null) {
      return;
    }
    isLooking = false;
    final String dimension = minecraft.level.dimension().identifier().toString();
    lines = timers.stream().map(timer -> line(timer, dimension)).toList();
  }

  private static CornerLine line(ItemsTimer timer, String playerDimension) {
    return new CornerLine(
        timer.describe(playerDimension).stream()
            .map(ChatComponents::toComponent)
            .map(Component::getString)
            .toList(),
        Optional.of(ItemsCompass.pointingAt(timer.place())),
        timer.isCounting() ? CornerLine.WHITE : CornerLine.GRAY);
  }
}
