package ai.mcbi.settings;

import ai.mcbi.account.AccountLink;
import ai.mcbi.answers.ChatComponents;
import ai.mcbi.answers.ChatText;
import ai.mcbi.config.Config;
import ai.mcbi.port.ClientGameCalls;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

// Lays out SettingsList. Sizes are in GUI units, the game's scaled pixels.
public final class SettingsScreen extends Screen {
  // The sizes, spaces and colors below are the settings screen design's.
  private static final int HEADER_HEIGHT = 28;
  private static final int FOOTER_HEIGHT = 28;
  private static final int COLUMN_WIDTH = 340;
  private static final int ROW_MIN_HEIGHT = 24;
  private static final int VALUE_BUTTON_WIDTH = 85;
  private static final int VALUE_BUTTON_HEIGHT = 20;
  private static final int FOOTER_BUTTON_WIDTH = 100;
  private static final int FOOTER_BUTTON_GAP = 5;
  // With the list's own 4 units of top padding, the design's 7.
  private static final int SPACE_ABOVE_COLUMN = 3;
  private static final int SPACE_ABOVE_HEADING = 3;
  private static final int SPACE_BETWEEN_ROWS = 3;
  private static final int TEXT_TO_BUTTON_GAP = 8;
  private static final int NAME_TO_DESCRIPTION_GAP = 1;
  private static final int HEADING_COLOR = 0xFFFFFFA0;
  private static final int COUNTS_COLOR = 0xFFD8D8D8;
  private static final int NAME_COLOR = 0xFFFFFFFF;
  private static final int DESCRIPTION_COLOR = 0xFFB4B4B4;

  // The game's gap between a row and the scrollbar.
  private static final int SCROLLBAR_GAP = 2;

  // On a narrow screen the column shrinks so the row's padding, the gap and the scrollbar stay
  // inside the screen, with the same space on the left.
  private static final int COLUMN_SIDE_MARGIN =
      SettingsColumn.Line.CONTENT_PADDING
          + AbstractScrollArea.SCROLLBAR_WIDTH
          + SCROLLBAR_GAP
          + AbstractScrollArea.SCROLLBAR_WIDTH;

  private final Optional<Screen> parent;
  private final SettingsDraft draft;
  private final Consumer<Config> save;
  private final AccountLink account;
  private Optional<ChatText> worldCounts = Optional.empty();
  private HeaderAndFooterLayout layout =
      new HeaderAndFooterLayout(this, HEADER_HEIGHT, FOOTER_HEIGHT);
  private Optional<SettingsColumn> column = Optional.empty();

  // save runs on Done with the changed settings; Cancel and Escape run nothing.
  public SettingsScreen(
      Optional<Screen> parent, Config start, Consumer<Config> save, AccountLink account) {
    super(Component.translatable("mcbi.settings.title"));
    this.parent = parent;
    this.draft = new SettingsDraft(start);
    this.save = save;
    this.account = account;
  }

  // Rebuilds only while shown; otherwise init picks the counts up.
  public void showWorldCounts(ChatText counts) {
    worldCounts = Optional.of(counts);
    if (ClientGameCalls.screen().equals(Optional.of(this))) {
      rebuildKeepingScroll();
    }
  }

  public void showAccountChange() {
    rebuildKeepingScroll();
  }

  @Override
  public void onClose() {
    ClientGameCalls.setScreen(parent);
  }

  // Runs again on every rebuild, so the layout starts empty each time.
  @Override
  protected void init() {
    // Signing out turned sharing off; Done would save the draft's earlier value over that.
    if (account.handle().isEmpty()) {
      draft.turnSharingOff();
    }
    layout = new HeaderAndFooterLayout(this, HEADER_HEIGHT, FOOTER_HEIGHT);
    layout.addTitleHeader(title, font);
    column = Optional.of(layout.addToContents(buildColumn()));
    final LinearLayout footer =
        layout.addToFooter(LinearLayout.horizontal().spacing(FOOTER_BUTTON_GAP));
    footer.addChild(
        Button.builder(CommonComponents.GUI_CANCEL, button -> onClose())
            .width(FOOTER_BUTTON_WIDTH)
            .build());
    footer.addChild(
        Button.builder(CommonComponents.GUI_DONE, button -> saveAndClose())
            .width(FOOTER_BUTTON_WIDTH)
            .build());
    layout.visitWidgets(this::addRenderableWidget);
    layout.arrangeElements();
    column.get().updateSize(width, layout);
  }

  // Rebuilt on a resize and on the return from Key Binds; the scroll position is kept.
  @Override
  protected void repositionElements() {
    rebuildKeepingScroll();
  }

  private void rebuildKeepingScroll() {
    final double scroll = column.map(SettingsColumn::scrollAmount).orElse(0.0);
    rebuildWidgets();
    column.ifPresent(shown -> shown.setScrollAmount(scroll));
  }

  private void saveAndClose() {
    save.accept(draft.current());
    onClose();
  }

  private SettingsColumn buildColumn() {
    final int columnWidth = Math.min(COLUMN_WIDTH, width - 2 * COLUMN_SIDE_MARGIN);
    final var built =
        new SettingsColumn(
            minecraft,
            new SettingsColumn.ColumnSize(
                width,
                layout.getContentHeight(),
                layout.getHeaderHeight(),
                columnWidth,
                ROW_MIN_HEIGHT + SPACE_BETWEEN_ROWS));
    int spaceAboveHeading = SPACE_ABOVE_COLUMN + SPACE_ABOVE_HEADING;
    for (SettingSection section : SettingsList.SECTIONS) {
      addSection(built, section, columnWidth, spaceAboveHeading);
      spaceAboveHeading = SPACE_ABOVE_HEADING;
    }
    if (account.handle().isPresent()) {
      addSection(built, SettingsList.SIGNED_IN_ACCOUNT, columnWidth, SPACE_ABOVE_HEADING);
    } else if (account.isAccountsRequired()) {
      addSection(built, SettingsList.SIGNED_OUT_ACCOUNT, columnWidth, SPACE_ABOVE_HEADING);
    }
    return built;
  }

  private void addSection(
      SettingsColumn built, SettingSection section, int columnWidth, int spaceAboveHeading) {
    addHeading(built, section, columnWidth, spaceAboveHeading);
    for (SettingRow row : section.rows()) {
      addRow(built, row, columnWidth);
    }
  }

  private void addHeading(
      SettingsColumn built, SettingSection section, int columnWidth, int spaceAbove) {
    final List<FormattedCharSequence> heading =
        font.split(Component.translatable(section.headingKey()), columnWidth);
    built.addLine(
        new SettingsColumn.TextLine(
            font, heading, new SettingsColumn.TextStyle(HEADING_COLOR, true), spaceAbove),
        spaceAbove + heading.size() * font.lineHeight + SPACE_BETWEEN_ROWS);
    if (!section.showsWorldCounts() || worldCounts.isEmpty()) {
      return;
    }
    final List<FormattedCharSequence> counts =
        font.split(ChatComponents.toComponent(worldCounts.get()), columnWidth);
    built.addLine(
        new SettingsColumn.TextLine(
            font, counts, new SettingsColumn.TextStyle(COUNTS_COLOR, false), 0),
        counts.size() * font.lineHeight + SPACE_BETWEEN_ROWS);
  }

  private void addRow(SettingsColumn built, SettingRow row, int columnWidth) {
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
    built.addLine(
        new SettingsColumn.RowLine(font, text, button(row, name), style),
        bodyHeight + SPACE_BETWEEN_ROWS);
  }

  private Component description(SettingRow row) {
    if (row instanceof SettingRow.Account accountRow && account.handle().isPresent()) {
      return Component.translatable(accountRow.signedInDescriptionKey(), account.handle().get());
    }
    return Component.translatable(row.descriptionKey());
  }

  // Narrated with the row's name, since the button shows only the value.
  private Button button(SettingRow row, Component name) {
    final ButtonAction action =
        switch (row) {
          case SettingRow.Value value -> valueAction(value);
          case SettingRow.Keys keys ->
              new ButtonAction(
                  Component.translatable(keys.buttonKey()),
                  button ->
                      ClientGameCalls.setScreen(
                          Optional.of(new KeyBindsScreen(this, minecraft.options))));
          case SettingRow.Account accountRow -> accountAction(accountRow);
        };
    return Button.builder(action.message(), action.onPress())
        .size(VALUE_BUTTON_WIDTH, VALUE_BUTTON_HEIGHT)
        .createNarration(message -> CommonComponents.optionNameValue(name, message.get()))
        .build();
  }

  private record ButtonAction(Component message, Button.OnPress onPress) {}

  private ButtonAction accountAction(SettingRow.Account row) {
    if (account.handle().isPresent()) {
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
