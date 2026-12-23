package ai.mcbi.ask;

import ai.mcbi.answers.WantedTrade;
import ai.mcbi.settings.ScreenTab;

// What a world_action line in the answer stream asks the mod to answer from the journal.
public sealed interface WorldAction {
  // structureGroup has a group key's shape, such as village, but may be one this mod does not know.
  record NearestStructure(String structureGroup) implements WorldAction {}

  record ListStructures() implements WorldAction {}

  record LastDeath() implements WorldAction {}

  record JournalSummary() implements WorldAction {}

  record FavoritePlaces() implements WorldAction {}

  record LeastExplored() implements WorldAction {}

  // biome is an id in the game's form, which this version of the game may not have. So are the ids
  // in a WantedTrade.
  record NearestBiome(String biome) implements WorldAction {}

  record FindTrade(WantedTrade wanted) implements WorldAction {}

  record CurrentSession() implements WorldAction {}

  record LastSession() implements WorldAction {}

  record ListPortals() implements WorldAction {}

  record OpenScreen(ScreenTab tab) implements WorldAction {}

  record SignIn() implements WorldAction {}

  record SignOut() implements WorldAction {}

  // An action this version does not know, or one sent without the args it needs.
  record Unsupported(String name) implements WorldAction {}
}
