package ai.mcbi.ask;

// What a world_action line in the answer stream asks the mod to answer from the journal.
public sealed interface WorldAction {
  // structureGroup has a group key's shape, such as village, but may be one this mod does not know.
  record NearestStructure(String structureGroup) implements WorldAction {}

  record ListStructures() implements WorldAction {}

  record LastDeath() implements WorldAction {}

  record JournalSummary() implements WorldAction {}

  record FavoritePlaces() implements WorldAction {}

  // An action this version does not know, or one sent without the args it needs.
  record Unsupported(String name) implements WorldAction {}
}
