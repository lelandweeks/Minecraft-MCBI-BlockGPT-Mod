package ai.mcbi.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import ai.mcbi.config.Config;
import ai.mcbi.config.ConfigFile;
import ai.mcbi.config.ConfigState;
import ai.mcbi.config.Corner;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SettingsListTest {
  @TempDir Path folder;

  @Test
  void eachSettingIsWrittenToTheFileAndReadBack() {
    final Path path = folder.resolve(ConfigFile.NAME);
    for (SettingRow.Value row : valueRows()) {
      final Config pressed = row.press().apply(Config.DEFAULT);
      assertNotEquals(Config.DEFAULT, pressed, row.nameKey());

      new ConfigState(path, Config.DEFAULT).change(pressed);

      assertEquals(pressed, ConfigFile.load(path), row.nameKey());
      assertNotEquals(
          row.valueKey().apply(Config.DEFAULT), row.valueKey().apply(pressed), row.nameKey());
    }
  }

  @Test
  void theCornerCyclesThroughAllFourInOrder() {
    final SettingRow.Value corner =
        valueRows().stream()
            .filter(row -> row.nameKey().equals("mcbi.settings.structure_stack_corner"))
            .findFirst()
            .orElseThrow();
    Config config = Config.DEFAULT;
    for (Corner expected :
        List.of(Corner.LOWER_RIGHT, Corner.UPPER_LEFT, Corner.UPPER_RIGHT, Corner.LOWER_LEFT)) {
      config = corner.press().apply(config);
      assertEquals(expected, config.structureStackCorner());
    }
  }

  @Test
  void cancelLeavesTheConfigFileAsItWas() throws IOException {
    final Path path = folder.resolve(ConfigFile.NAME);
    final var inUse = new Config(false, Corner.UPPER_LEFT, true, false, true, false);
    ConfigFile.save(path, inUse);
    final String before = Files.readString(path);
    final var state = new ConfigState(path, ConfigFile.load(path));

    final var draft = new SettingsDraft(state.readFile());
    valueRows().forEach(draft::press);

    assertNotEquals(inUse, draft.current());
    assertEquals(before, Files.readString(path));
    assertEquals(inUse, state.current());
  }

  @Test
  void unlinkingWhileTheScreenIsOpenLeavesTheHistoryOffOnDone() {
    final var draft =
        new SettingsDraft(new Config(false, Corner.UPPER_LEFT, true, true, true, false));

    draft.takeWorldHistory(false);

    assertEquals(new Config(false, Corner.UPPER_LEFT, true, false, true, false), draft.current());
  }

  @Test
  void aFileBrokenByHandOpensWithTheSettingsInUse() throws IOException {
    final Path path = folder.resolve(ConfigFile.NAME);
    final var inUse = new Config(false, Corner.UPPER_RIGHT, false, false, true, false);
    final var state = new ConfigState(path, inUse);
    Files.writeString(path, "{\"journal_enabled\": \"no\"}");

    assertEquals(inUse, state.readFile());
  }

  @Test
  void openingAndCancellingWithNoFileWritesNone() {
    final Path path = folder.resolve(ConfigFile.NAME);
    final var state = new ConfigState(path, Config.DEFAULT);

    final var draft = new SettingsDraft(state.readFile());
    valueRows().forEach(draft::press);

    assertEquals(Config.DEFAULT, state.readFile());
    assertFalse(Files.exists(path));
  }

  private static Stream<SettingRow.Value> value(SettingRow row) {
    return switch (row) {
      case SettingRow.Value value -> Stream.of(value);
      case SettingRow.ServerValue serverValue -> Stream.of(serverValue.value());
      default -> Stream.empty();
    };
  }

  private static List<SettingRow.Value> valueRows() {
    return SettingsList.LINKED.stream()
        .flatMap(section -> section.rows().stream())
        .flatMap(SettingsListTest::value)
        .toList();
  }
}
