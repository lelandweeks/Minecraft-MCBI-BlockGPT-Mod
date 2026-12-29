package ai.mcbi.portals;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

// The game made a nether portal in a level for an entity going there, and has not moved it yet.
// Runs
// on the integrated server's thread.
@FunctionalInterface
public interface PortalMade {
  Event<PortalMade> EVENT =
      EventFactory.createArrayBacked(
          PortalMade.class,
          listeners ->
              (level, entity) -> {
                for (PortalMade listener : listeners) {
                  listener.made(level, entity);
                }
              });

  void made(ServerLevel level, Entity entity);
}
