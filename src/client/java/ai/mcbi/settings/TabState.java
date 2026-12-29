package ai.mcbi.settings;

import ai.mcbi.journal.Place;
import ai.mcbi.pictures.SavedPicture;
import ai.mcbi.portals.PortalPage;
import ai.mcbi.yourworld.WorldPage;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;

// What the World history or the Portals tab shows.
sealed interface TabState {
  record Loading() implements TabState {}

  record Message(Component text) implements TabState {}

  // hasMemory is whether the open world has world history from before it was turned off.
  record MemoryOff(boolean hasMemory) implements TabState {}

  record World(WorldPage page) implements TabState {}

  // pictures are by the position their portal has in the page, the newest first.
  record Portals(PortalPage page, Map<Place, List<SavedPicture>> pictures) implements TabState {
    public Portals {
      pictures = Map.copyOf(pictures);
    }
  }
}
