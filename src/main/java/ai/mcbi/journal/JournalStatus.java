package ai.mcbi.journal;

import java.nio.file.Path;

public sealed interface JournalStatus {
  record NotOpen() implements JournalStatus {}

  record Recording(Path folder, JournalCounts counts, boolean hasSaveFailed)
      implements JournalStatus {}

  record Unreadable(Path folder) implements JournalStatus {}

  record TooNew(Path folder) implements JournalStatus {}
}
