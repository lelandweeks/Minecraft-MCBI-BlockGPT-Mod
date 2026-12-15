package ai.mcbi.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigFileTest {
  @TempDir Path folder;

  @Test
  void fileWithoutStructureStackSettingsShowsTheStackLowerLeft() throws IOException {
    assertEquals(
        new Config(false, Corner.LOWER_LEFT, true, false), load("{\"journal_enabled\": false}"));
  }

  @Test
  void structureStackSettingsAreRead() throws IOException {
    assertEquals(
        new Config(true, Corner.UPPER_RIGHT, false, false),
        load("{\"structure_stack_corner\": \"upper_right\", \"structure_stack_shown\": false}"));
  }

  @Test
  void sharingWorldDetailsIsReadAndIsOffWhenMissing() throws IOException {
    assertTrue(load("{\"share_world_details\": true}").isSharingWorldDetails());
    assertFalse(load("{\"share_world_details\": false}").isSharingWorldDetails());
    assertFalse(load("{}").isSharingWorldDetails());
    assertFalse(load("{\"share_world_details\": \"true\"}").isSharingWorldDetails());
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
    final var config = new Config(false, Corner.LOWER_RIGHT, false, true);
    ConfigFile.save(path, config);
    assertEquals(config, ConfigFile.load(path));
  }

  private Config load(String text) throws IOException {
    final Path path = folder.resolve(ConfigFile.NAME);
    Files.writeString(path, text);
    return ConfigFile.load(path);
  }
}
