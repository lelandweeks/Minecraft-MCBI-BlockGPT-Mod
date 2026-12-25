package ai.mcbi.portals;

import ai.mcbi.answers.ChatText;
import ai.mcbi.answers.Position;
import ai.mcbi.journal.Place;
import java.util.Optional;

// Gives the name of the favorite place a portal stands in.
@FunctionalInterface
public interface PortalNames {
  Optional<String> at(Place portal);

  // The place's name, or the portal's position when it has none.
  default ChatText describe(Place portal) {
    return at(portal).<ChatText>map(ChatText.Plain::new).orElseGet(() -> position(portal));
  }

  static ChatText position(Place place) {
    return Position.describe(place.x(), place.y(), place.z());
  }
}
