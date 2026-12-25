package ai.mcbi.answers;

import ai.mcbi.journal.Place;
import java.util.Map;
import java.util.UUID;

// The items still on the ground from the player's death at place, by the id of their entity.
public record DeathItems(Place place, Map<UUID, DroppedItem> items) {
  public DeathItems {
    items = Map.copyOf(items);
  }
}
