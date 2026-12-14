package ai.mcbi.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigFileTest {
  @TempDir Path folder;

  @Test
  void fileWithoutStructureStackSettingsShowsTheStackLowerLeft() throws IOException {
    assertEquals(new Config(false, Corner.LOWER_LEFT, true), load("{\"journal_enabled\": false}"));
  }

  @Test
  void structureStackSettingsAreRead() throws IOException {
    assertEquals(
        new Config(true, Corner.UPPER_RIGHT, false),
        load("{\"structure_stack_corner\": \"upper_right\", \"structure_stack_shown\": false}"));
  }

  @Test
  void unknownCornerGivesTheDefaults() throws IOException {
    assertEquals(
        Config.DEFAULT,
        load("{\"journal_enabled\": false, \"structure_stack_corner\": \"middle\"}"));
  }

  @Test
  void savedSettingsReadBackTheSame() {
    final Path path = folder.resolve(ConfigFile.NAME);
    final var config = new Config(false, Corner.LOWER_RIGHT, false);
    ConfigFile.save(path, config);
    assertEquals(config, ConfigFile.load(path));
  }

  private Config load(String text) throws IOException {
    final Path path = folder.resolve(ConfigFile.NAME);
    Files.writeString(path, text);
    return ConfigFile.load(path);
  }
}
