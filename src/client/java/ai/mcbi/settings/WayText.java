package ai.mcbi.settings;

import ai.mcbi.portals.PortalRow;
import java.util.Optional;
import net.minecraft.network.chat.Component;

// How two portals link, as the Portals tab writes it.
final class WayText {
  private WayText() {}

  static Optional<Component> arrow(PortalRow.Way way) {
    return way.arrowKey().map(Component::translatable);
  }

  static Component words(PortalRow.Way way) {
    return Component.translatable(way.wordsKey());
  }

  static Component oneLine(PortalRow.Way way) {
    return arrow(way)
        .<Component>map(arrow -> Component.empty().append(arrow).append(" ").append(words(way)))
        .orElseGet(() -> words(way));
  }
}
