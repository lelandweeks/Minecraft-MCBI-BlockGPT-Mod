package ai.mcbi.pictures;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;

// The game has drawn the world of a frame, and not yet the player's hand or its interface. Runs on
// the client thread, every frame.
@FunctionalInterface
public interface WorldDrawn {
  Event<WorldDrawn> EVENT =
      EventFactory.createArrayBacked(
          WorldDrawn.class,
          listeners ->
              () -> {
                for (WorldDrawn listener : listeners) {
                  listener.drawn();
                }
              });

  void drawn();
}
