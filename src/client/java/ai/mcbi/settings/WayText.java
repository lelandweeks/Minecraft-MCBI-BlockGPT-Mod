package ai.mcbi.settings;

import ai.mcbi.portals.PortalRow;
import net.minecraft.network.chat.Component;

// How two portals link, as the Portals tab writes it.
final class WayText {
  private WayText() {}

  static Component arrow(PortalRow.Way way) {
    return Component.translatable(way.arrowKey());
  }

  static Component words(PortalRow.Way way) {
    return Component.translatable(way.wordsKey());
  }

  static Component oneLine(PortalRow.Way way) {
    return Component.empty().append(arrow(way)).append(" ").append(words(way));
  }
}
