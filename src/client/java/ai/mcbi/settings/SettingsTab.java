package ai.mcbi.settings;

import ai.mcbi.account.AccountLink;
import ai.mcbi.config.ConfigState;
import ai.mcbi.estimates.ServerEstimates;
import ai.mcbi.port.ClientGameCalls;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

// Fills the Settings tab with SettingsList. Sizes are in GUI units, the game's scaled pixels.
final class SettingsTab {
  // The sizes, spaces and colors below are the settings screen design's.
  static final int COLUMN_WIDTH = 340;
  private static final int ROW_MIN_HEIGHT = 24;
  private static final int VALUE_BUTTON_WIDTH = 85;
  private static final int VALUE_BUTTON_HEIGHT = 20;
  // With the list's own 4 units of top padding, the design's 7.
  private static final int SPACE_ABOVE_COLUMN = 3;
  private static final int SPACE_ABOVE_HEADING = 3;
  private static final int SPACE_BETWEEN_ROWS = 3;
  private static final int TEXT_TO_BUTTON_GAP = 8;
  private static final int NAME_TO_DESCRIPTION_GAP = 1;
  private static final int NAME_COLOR = 0xFFFFFFFF;
  private static final int DESCRIPTION_COLOR = 0xFFB4B4B4;

  // The mouse wheel scrolls half of it for each step.
  static final int SCROLL_STEP_HEIGHT = ROW_MIN_HEIGHT + SPACE_BETWEEN_ROWS;

  private final SettingsScreen screen;
  private final SettingsDraft draft;
  private final ConfigState config;
  private final AccountLink account;
  private final NewHistoryRow newHistory;
  private final StoredWorldRow storedWorld;
  private final ServerEstimates estimates;

  SettingsTab(SettingsScreen screen, SettingsDraft draft, Settings.Sources sources) {
    this.screen = screen;
    this.draft = draft;
    this.config = sources.config();
    this.account = sources.account();
    this.newHistory = new NewHistoryRow(sources.recorder(), sources.store());
    this.storedWorld = new StoredWorldRow(sources.sync(), sources.account());
    this.estimates = sources.estimates();
  }

  void fill(SettingsColumn column, Font font, int columnWidth) {
    int spaceAboveHeading = SPACE_ABOVE_COLUMN + SPACE_ABOVE_HEADING;
    for (SettingSection section : isLinked() ? SettingsList.LINKED : SettingsList.NOT_LINKED) {
      addHeading(column, font, section, new HeadingSize(columnWidth, spaceAboveHeading));
      spaceAboveHeading = SPACE_ABOVE_HEADING;
      for (SettingRow row : section.rows()) {
        if (isShown(row)) {
          addRow(column, font, row, columnWidth);
        }
      }
    }
  }

  private boolean isShown(SettingRow row) {
    return switch (row) {
      case SettingRow.NewHistory history -> newHistory.isShown();
      case SettingRow.StoredWorld world -> storedWorld.isShown();
      default -> true;
    };
  }

  private boolean isLinked() {
    return account.handle().isPresent();
  }

  private record HeadingSize(int width, int spaceAbove) {}

  private static void addHeading(
      SettingsColumn column, Font font, SettingSection section, HeadingSize size) {
    final WrappedText heading =
        WrappedText.of(font, Component.translatable(section.headingKey()), size.width());
    column.addLine(
        new HeadingLine(heading, size.spaceAbove()),
        size.spaceAbove() + heading.height() + SPACE_BETWEEN_ROWS);
  }

  private void addRow(SettingsColumn column, Font font, SettingRow row, int columnWidth) {
    final Component name = Component.translatable(row.nameKey());
    final int textWidth = columnWidth - VALUE_BUTTON_WIDTH - TEXT_TO_BUTTON_GAP;
    final var text =
        new SettingsColumn.RowText(
            font.split(name, textWidth), font.split(description(row), textWidth));
    final int textHeight =
        (text.name().size() + text.description().size()) * font.lineHeight
            + NAME_TO_DESCRIPTION_GAP;
    final int bodyHeight = Math.max(ROW_MIN_HEIGHT, textHeight);
    final var style =
        new SettingsColumn.RowStyle(
            NAME_COLOR, DESCRIPTION_COLOR, NAME_TO_DESCRIPTION_GAP, bodyHeight);
    column.addLine(
        new SettingsColumn.RowLine(font, text, button(row, name), style),
        bodyHeight + SPACE_BETWEEN_ROWS);
  }

  private Component description(SettingRow row) {
    return switch (row) {
      case SettingRow.Value value -> valueDescription(value);
      case SettingRow.ServerValue serverValue ->
          isOffByServer(row)
              ? Component.translatable(serverValue.offDescriptionKey())
              : valueDescription(serverValue.value());
      case SettingRow.Keys keys -> Component.translatable(keys.descriptionKey());
      case SettingRow.NewHistory history -> Component.translatable(history.descriptionKey());
      case SettingRow.StoredWorld world ->
          storedWorld.description(config.current().isWorldHistoryOn());
      case SettingRow.Account accountRow ->
          account
              .handle()
              .map(handle -> Component.translatable(accountRow.signedInDescriptionKey(), handle))
              .orElseGet(() -> Component.translatable(accountRow.descriptionKey()));
    };
  }

  private static Component valueDescription(SettingRow.Value row) {
    return row.descriptionKey().map(Component::translatable).orElseGet(Component::empty);
  }

  private boolean isOffByServer(SettingRow row) {
    return row instanceof SettingRow.ServerValue && estimates.isOffByServer();
  }

  // Narrated with the row's name, since the button shows only the value.
  private Button button(SettingRow row, Component name) {
    final ButtonAction action =
        switch (row) {
          case SettingRow.Value value -> valueAction(value);
          case SettingRow.ServerValue serverValue ->
              isOffByServer(row)
                  ? new ButtonAction(
                      Component.translatable(serverValue.offValueKey()), button -> {})
                  : valueAction(serverValue.value());
          case SettingRow.Keys keys ->
              new ButtonAction(
                  Component.translatable(keys.buttonKey()),
                  button ->
                      ClientGameCalls.setScreen(
                          Optional.of(
                              new KeyBindsScreen(screen, Minecraft.getInstance().options))));
          case SettingRow.NewHistory history ->
              new ButtonAction(
                  Component.translatable(history.buttonKey()), button -> newHistory.press(screen));
          case SettingRow.StoredWorld world ->
              new ButtonAction(storedWorld.buttonText(), button -> storedWorld.press(screen));
          case SettingRow.Account accountRow -> accountAction(accountRow);
        };
    final Button built =
        Button.builder(action.message(), action.onPress())
            .size(VALUE_BUTTON_WIDTH, VALUE_BUTTON_HEIGHT)
            .createNarration(message -> CommonComponents.optionNameValue(name, message.get()))
            .build();
    built.active = !isOffByServer(row);
    return built;
  }

  private record ButtonAction(Component message, Button.OnPress onPress) {}

  private ButtonAction accountAction(SettingRow.Account row) {
    if (isLinked()) {
      return new ButtonAction(
          Component.translatable(row.signedInButtonKey()), button -> account.signOut());
    }
    return new ButtonAction(
        Component.translatable(row.buttonKey()), button -> account.signInFromSettings());
  }

  private ButtonAction valueAction(SettingRow.Value row) {
    return new ButtonAction(
        valueText(row),
        button -> {
          draft.press(row);
          button.setMessage(valueText(row));
        });
  }

  private Component valueText(SettingRow.Value row) {
    return Component.translatable(row.valueKey().apply(draft.current()));
  }
}
