package ai.mcbi.journal;

import java.nio.file.Path;

public sealed interface JournalStatus {
  record NotOpen() implements JournalStatus {}

  record Recording(Path path, JournalCounts counts, boolean hasSaveFailed)
      implements JournalStatus {}

  record Unreadable(Path path) implements JournalStatus {}

  record TooNew(Path path) implements JournalStatus {}
}
