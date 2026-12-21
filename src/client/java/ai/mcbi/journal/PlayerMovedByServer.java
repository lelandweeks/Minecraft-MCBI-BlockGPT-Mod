package ai.mcbi.journal;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;

// The server set the player's position, as it does for a teleport. Runs on the client thread.
@FunctionalInterface
public interface PlayerMovedByServer {
  Event<PlayerMovedByServer> EVENT =
      EventFactory.createArrayBacked(
          PlayerMovedByServer.class,
          listeners ->
              () -> {
                for (PlayerMovedByServer listener : listeners) {
                  listener.moved();
                }
              });

  void moved();
}
