package ai.mcbi.journal;

import java.nio.file.Path;

public sealed interface WorldSource {
  // folder is the world's save folder.
  record Save(Path folder, long seed) implements WorldSource {}

  // address is as it is saved in the server list. HistoryNumber describes historyNumber.
  record Server(String address, int historyNumber) implements WorldSource {}

  record Realm(long id, int historyNumber) implements WorldSource {}
}
