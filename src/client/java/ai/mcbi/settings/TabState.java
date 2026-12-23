package ai.mcbi.settings;

import ai.mcbi.portals.PortalPage;
import ai.mcbi.yourworld.WorldPage;
import net.minecraft.network.chat.Component;

// What the Your world or the Portals tab shows.
sealed interface TabState {
  record Loading() implements TabState {}

  record Message(Component text) implements TabState {}

  // hasMemory is whether the open world has world memory from before it was turned off.
  record MemoryOff(boolean hasMemory) implements TabState {}

  record World(WorldPage page) implements TabState {}

  record Portals(PortalPage page) implements TabState {}
}
