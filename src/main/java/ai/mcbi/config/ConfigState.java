package ai.mcbi.config;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

// The settings in use. Client thread only.
public final class ConfigState {
  private final Path path;
  private final List<Consumer<Config>> listeners = new ArrayList<>();
  private Config current;

  public ConfigState(Path path, Config current) {
    this.path = path;
    this.current = current;
  }

  public Config current() {
    return current;
  }

  // config/mcbi.json as it is on disk, which hand edits may have changed since the game started;
  // the settings in use when the file is missing, unreadable or invalid.
  public Config readFile() {
    return ConfigFile.read(path).orElse(current);
  }

  // False when the file could not be written; changed is still in use until the game closes.
  public boolean change(Config changed) {
    current = changed;
    final boolean hasSaved = ConfigFile.save(path, changed);
    for (Consumer<Config> listener : listeners) {
      listener.accept(changed);
    }
    return hasSaved;
  }

  public void listen(Consumer<Config> listener) {
    listeners.add(listener);
  }
}
