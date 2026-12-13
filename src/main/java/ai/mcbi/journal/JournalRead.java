package ai.mcbi.journal;

public sealed interface JournalRead {
  record Loaded(Journal journal) implements JournalRead {}

  // Written by a newer version of the mod, whose format this version cannot know.
  record TooNew(int schemaVersion) implements JournalRead {}

  record Unreadable(String reason) implements JournalRead {}
}
