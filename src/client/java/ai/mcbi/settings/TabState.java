package ai.mcbi.settings;

import ai.mcbi.journal.Place;
import ai.mcbi.portals.PortalPage;
import ai.mcbi.yourworld.WorldPage;
import java.nio.file.Path;
import java.util.Map;
import net.minecraft.network.chat.Component;

// What the Your world or the Portals tab shows.
sealed interface TabState {
  record Loading() implements TabState {}

  record Message(Component text) implements TabState {}

  // hasMemory is whether the open world has world memory from before it was turned off.
  record MemoryOff(boolean hasMemory) implements TabState {}

  record World(WorldPage page) implements TabState {}

  // pictures are the files with a picture, by the position their portal has in the page.
  record Portals(PortalPage page, Map<Place, Path> pictures) implements TabState {
    public Portals {
      pictures = Map.copyOf(pictures);
    }
  }
}
