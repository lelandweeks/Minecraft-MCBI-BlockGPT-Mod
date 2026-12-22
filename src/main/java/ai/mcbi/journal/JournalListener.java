package ai.mcbi.journal;

import java.nio.file.Path;

// Both methods run on the journal thread.
public interface JournalListener {
  // Not called for a journal whose world the mod could not give an id.
  void opened(Path folder, WorldRecord world);

  // Runs once every event is in events.jsonl.
  void closed();
}
