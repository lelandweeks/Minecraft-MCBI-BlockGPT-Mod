package ai.mcbi.answers;

import ai.mcbi.access.FeatureAccess;
import ai.mcbi.config.ConfigState;
import ai.mcbi.journal.Place;
import ai.mcbi.port.ClientGameCalls;
import net.minecraft.client.Minecraft;

// The line in chat after the player respawns.
public final class DeathLine {
  private final ConfigState config;
  private final FeatureAccess access;
  private final DroppedItems droppedItems;

  public DeathLine(ConfigState config, FeatureAccess access, DroppedItems droppedItems) {
    this.config = config;
    this.access = access;
    this.droppedItems = droppedItems;
  }

  // Client thread only.
  public void show(Place death, Place player) {
    if (!config.current().isDeathLineShown() || !access.isAllowed()) {
      return;
    }
    final Minecraft minecraft = Minecraft.getInstance();
    droppedItems
        .latest()
        .thenAccept(dropped -> {
          final ChatText line = DeathAnswer.describeRespawn(death, player, dropped);
          minecraft.execute(() -> ClientGameCalls.showInChat(ChatComponents.toComponent(line)));
        });
  }
}
