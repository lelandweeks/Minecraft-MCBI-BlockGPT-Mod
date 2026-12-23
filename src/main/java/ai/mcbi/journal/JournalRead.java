package ai.mcbi.journal;

public sealed interface JournalRead {
  // eventCount is how many lines of events.jsonl state.json reflected, 0 when it was not used.
  // isWithoutSightings is whether state.json left the villager sightings of those lines out.
  record Loaded(Journal journal, int eventCount, boolean isWithoutSightings)
      implements JournalRead {}

  // Written by a newer version of the mod, whose format this version cannot know.
  record TooNew(int schemaVersion) implements JournalRead {}

  record Unreadable(String reason) implements JournalRead {}
}
