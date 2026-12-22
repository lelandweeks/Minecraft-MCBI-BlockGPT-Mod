package ai.mcbi.journal;

import java.nio.file.Path;

public sealed interface WorldSource {
  // folder is the world's save folder.
  record Save(Path folder, long seed) implements WorldSource {}

  // address is as it is saved in the server list.
  record Server(String address) implements WorldSource {}

  record Realm(long id) implements WorldSource {}
}
