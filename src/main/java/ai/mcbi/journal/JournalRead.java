package ai.mcbi.journal;

import java.util.Set;

public sealed interface JournalRead {
  // eventCount is how many lines of events.jsonl state.json reflected, 0 when it was not used.
  // leftOut holds the types of those lines that state.json has no field for.
  record Loaded(Journal journal, int eventCount, Set<String> leftOut) implements JournalRead {
    public Loaded {
      leftOut = Set.copyOf(leftOut);
    }
  }

  // Written by a newer version of the mod, whose format this version cannot know.
  record TooNew(int schemaVersion) implements JournalRead {}

  record Unreadable(String reason) implements JournalRead {}
}
