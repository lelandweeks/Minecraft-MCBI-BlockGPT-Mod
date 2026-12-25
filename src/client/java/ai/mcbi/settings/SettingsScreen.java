package ai.mcbi.settings;

import ai.mcbi.answers.ChatComponents;
import ai.mcbi.config.Config;
import ai.mcbi.journal.Place;
import ai.mcbi.journal.PortalStar;
import ai.mcbi.pictures.SavedPicture;
import ai.mcbi.port.ClientGameCalls;
import ai.mcbi.port.TabBar;
import ai.mcbi.port.TabPage;
import ai.mcbi.portals.PortalPage;
import ai.mcbi.portals.PortalRow;
import ai.mcbi.yourworld.WorldPage;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.tabs.TabManager;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

// The mod's screen: the Settings, Your world and Portals tabs. Sizes are in GUI units, the game's
// scaled pixels.
public final class SettingsScreen extends Screen {
  // The sizes and spaces below are the designs'.
  private static final int FOOTER_HEIGHT = 28;
  private static final int FOOTER_BUTTON_WIDTH = 100;
  private static final int FOOTER_BUTTON_HEIGHT = 20;
  private static final int FOOTER_BUTTON_GAP = 5;
  private static final int PAGE_WIDTH = 400;
  private static final int MESSAGE_WIDTH = 280;
  private static final int MESSAGE_BUTTON_WIDTH = 130;
  private static final int SPACE_BELOW_LINE = 5;

  // Chosen: below it, a label and its value no longer fit side by side in half the width.
  private static final int TWO_COLUMNS_MIN_WIDTH = 300;

  // The height of the game's tab bar, until the bar itself gives it.
  private static final int TAB_BAR_HEIGHT = 24;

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
  private final Settings.Sources sources;
  private final SettingsTab settingsTab;
  private final TabLoader loader;
  private PictureTextures textures;
  // When the draft last took the switch. True at first, so an unlinked player's starts off.
  private boolean wasLinked = true;
  private ScreenTab shownTab;
  private final Map<ScreenTab, TabState> states = new EnumMap<>(ScreenTab.class);
  private final Map<ScreenTab, SettingsColumn> columns = new EnumMap<>(ScreenTab.class);
  private HeaderAndFooterLayout layout =
      new HeaderAndFooterLayout(this, TAB_BAR_HEIGHT, FOOTER_HEIGHT);
  private Optional<TabBar> tabBar = Optional.empty();
  private Optional<Button> cancel = Optional.empty();
  private Optional<Button> done = Optional.empty();

  // save runs on Done with the changed settings; Cancel and Escape run nothing.
  SettingsScreen(Opening opening, Consumer<Config> save, Settings.Sources sources) {
    super(Component.translatable("mcbi.settings.title"));
    this.parent = opening.parent();
    this.draft = new SettingsDraft(opening.start());
    this.shownTab = opening.tab();
    this.save = save;
    this.sources = sources;
    this.settingsTab = new SettingsTab(this, draft, sources);
    this.loader = new TabLoader(sources);
    this.textures = new PictureTextures(sources.store());
    load(shownTab);
  }

  // start holds the saved settings.
  record Opening(Optional<Screen> parent, Config start, ScreenTab tab) {}

  void openTab(ScreenTab tab) {
    tabBar.orElseThrow().widget().selectTab(tab.ordinal(), false);
  }

  // After the player signed in or out, which can change what the tabs may show.
  void reload() {
    states.clear();
    load(shownTab);
    refresh();
  }

  // After the sync's status changed.
  public void refresh() {
    rebuildInPlace();
  }

  @Override
  public void onClose() {
    ClientGameCalls.setScreen(parent);
  }

  @Override
  public boolean keyPressed(KeyEvent event) {
    return tabBar.orElseThrow().widget().keyPressed(event) || super.keyPressed(event);
  }

  // Another screen can come back to this one, which then loads the pictures again.
  @Override
  public void removed() {
    textures.close();
    textures = new PictureTextures(sources.store());
  }

  // Runs again on every rebuild, so the layout starts empty each time.
  @Override
  protected void init() {
    // Linking and unlinking set the switch; Done would save the draft's earlier value over that.
    if (isLinked() != wasLinked) {
      wasLinked = isLinked();
      draft.takeWorldHistory(sources.config().current().isWorldHistoryOn());
    }
    layout = new HeaderAndFooterLayout(this, TAB_BAR_HEIGHT, FOOTER_HEIGHT);
    final List<TabPage> pages = new ArrayList<>();
    for (ScreenTab tab : ScreenTab.values()) {
      final SettingsColumn column = buildColumn(tab);
      columns.put(tab, column);
      pages.add(
          new TabPage(
              Component.translatable(tab.nameKey()),
              column,
              () -> column.updateSize(width, layout)));
    }
    final var manager =
        new TabManager(
            widget -> addRenderableWidget(widget),
            widget -> removeWidget(widget),
            selected -> show(ScreenTab.values()[pages.indexOf(selected)]),
            left -> {});
    final TabBar bar = TabBar.create(manager, width, pages);
    tabBar = Optional.of(bar);
    addRenderableWidget(bar.widget());
    layout.setHeaderHeight(bar.bottom());
    cancel = Optional.of(footerButton(CommonComponents.GUI_CANCEL, this::onClose));
    done = Optional.of(footerButton(CommonComponents.GUI_DONE, this::saveAndClose));
    bar.widget().selectTab(shownTab.ordinal(), false);
    manager.setTabArea(
        new ScreenRectangle(0, bar.bottom(), width, height - FOOTER_HEIGHT - bar.bottom()));
    placeFooterButtons();
  }

  // Rebuilt on a resize and on the return from Key Binds.
  @Override
  protected void repositionElements() {
    rebuildInPlace();
  }

  // Keeps the scroll position, and the focus on the tab bar, a page, a portal or a footer button.
  private void rebuildInPlace() {
    final Map<ScreenTab, Double> scrolls = new EnumMap<>(ScreenTab.class);
    columns.forEach((tab, column) -> scrolls.put(tab, column.scrollAmount()));
    final boolean isOnTabBar = tabBar.filter(bar -> getFocused() == bar.widget()).isPresent();
    final boolean isOnPage = getFocused() instanceof PageColumn;
    final Optional<Place> focusedPortal =
        Optional.ofNullable(columns.get(shownTab))
            .filter(column -> getFocused() == column)
            .flatMap(SettingsColumn::focusedPortal);
    final boolean isOnCancel = cancel.filter(button -> getFocused() == button).isPresent();
    final boolean isOnDone = done.filter(button -> getFocused() == button).isPresent();
    rebuildWidgets();
    scrolls.forEach((tab, scroll) -> columns.get(tab).setScrollAmount(scroll));
    if (isOnTabBar) {
      final TabNavigationBar bar = tabBar.orElseThrow().widget();
      setFocused(bar);
      // After the line above, which leaves none of the bar's tabs with the focus.
      bar.setFocused(bar.children().get(shownTab.ordinal()));
    } else if (isOnPage) {
      setFocused(columns.get(shownTab));
    } else if (focusedPortal.isPresent()) {
      setFocused(columns.get(shownTab));
      columns.get(shownTab).focusPortal(focusedPortal.get());
    } else if (isOnCancel) {
      setFocused(cancel.orElseThrow());
    } else if (isOnDone) {
      setFocused(done.orElseThrow());
    }
  }

  private void show(ScreenTab tab) {
    if (tab != shownTab) {
      shownTab = tab;
      load(tab);
    }
    placeFooterButtons();
  }

  // Shows what was loaded before until the new state arrives.
  private void load(ScreenTab tab) {
    switch (tab) {
      case SETTINGS -> {}
      case WORLD -> loader.loadWorld(state -> showState(tab, state));
      case PORTALS -> loader.loadPortals(state -> showState(tab, state));
    }
  }

  // Can come before the screen is shown, whose init then builds the state's widgets. A tab the
  // player has left loads again when they return to it.
  private void showState(ScreenTab tab, TabState state) {
    if (tab != shownTab) {
      return;
    }
    final boolean wasLoading = states.put(tab, state) == null;
    if (ClientGameCalls.screen().equals(Optional.of(this))) {
      rebuildInPlace();
      if (wasLoading) {
        // The narrator may have read "Loading…" by now, and reads on its own only after an input.
        triggerImmediateNarration(true);
      }
    }
  }

  private static Button footerButton(Component name, Runnable press) {
    return Button.builder(name, button -> press.run())
        .size(FOOTER_BUTTON_WIDTH, FOOTER_BUTTON_HEIGHT)
        .build();
  }

  // Only the Settings tab has something to cancel.
  private void placeFooterButtons() {
    if (cancel.isEmpty() || done.isEmpty()) {
      return;
    }
    final boolean hasCancel = shownTab == ScreenTab.SETTINGS;
    // Removing a button takes the focus from it.
    final boolean isOnDone = getFocused() == done.get();
    removeWidget(cancel.get());
    removeWidget(done.get());
    if (hasCancel) {
      addRenderableWidget(cancel.get());
    }
    addRenderableWidget(done.get());
    if (isOnDone) {
      setFocused(done.get());
    }
    final int top = height - FOOTER_HEIGHT + (FOOTER_HEIGHT - FOOTER_BUTTON_HEIGHT) / 2;
    final int bothWidth = 2 * FOOTER_BUTTON_WIDTH + FOOTER_BUTTON_GAP;
    cancel.get().setPosition((width - bothWidth) / 2, top);
    done.get()
        .setPosition(
            hasCancel
                ? (width + bothWidth) / 2 - FOOTER_BUTTON_WIDTH
                : (width - FOOTER_BUTTON_WIDTH) / 2,
            top);
  }

  private void saveAndClose() {
    save.accept(draft.current());
    onClose();
  }

  private boolean isLinked() {
    return sources.account().handle().isPresent();
  }

  private SettingsColumn buildColumn(ScreenTab tab) {
    final int designWidth = tab == ScreenTab.SETTINGS ? SettingsTab.COLUMN_WIDTH : PAGE_WIDTH;
    final int columnWidth = Math.min(designWidth, width - 2 * COLUMN_SIDE_MARGIN);
    final var size =
        new SettingsColumn.ColumnSize(
            width,
            layout.getContentHeight(),
            layout.getHeaderHeight(),
            columnWidth,
            SettingsTab.SCROLL_STEP_HEIGHT);
    final TabState state = states.getOrDefault(tab, new TabState.Loading());
    final SettingsColumn column =
        switch (state) {
          case TabState.World world -> new PageColumn(minecraft, size, PageText.of(world.page()));
          default -> new SettingsColumn(minecraft, size);
        };
    if (tab == ScreenTab.SETTINGS) {
      settingsTab.fill(column, font, columnWidth);
      return column;
    }
    switch (state) {
      case TabState.Loading loading ->
          addMessage(column, Component.translatable("mcbi.tab.loading"));
      case TabState.Message message -> addMessage(column, message.text());
      case TabState.MemoryOff off -> addMemoryOff(column, off);
      case TabState.World world -> addWorld(column, world.page(), columnWidth);
      case TabState.Portals portals -> addPortals(column, portals, columnWidth);
    }
    return column;
  }

  private void addWorld(SettingsColumn column, WorldPage page, int columnWidth) {
    addAbout(column, ChatComponents.toComponent(page.about()), columnWidth);
    final var stats =
        new StatsLine(
            font,
            columnWidth < TWO_COLUMNS_MIN_WIDTH
                ? List.of(page.oneColumn())
                : List.of(page.leftColumn(), page.rightColumn()),
            columnWidth);
    column.addLine(stats, stats.height());
  }

  private void addPortals(SettingsColumn column, TabState.Portals portals, int columnWidth) {
    final PortalPage page = portals.page();
    if (page.rows().isEmpty()) {
      addMessage(
          column,
          Optional.of(Component.translatable("mcbi.portals.none.title")),
          Component.translatable("mcbi.portals.none"));
      return;
    }
    addAbout(column, ChatComponents.toComponent(page.about()), columnWidth);
    final PortalGrid grid = PortalGrid.across(columnWidth);
    final var heading = new PortalHeadingLine(font, grid);
    column.addLine(heading, heading.height() + SPACE_BELOW_LINE);
    for (PortalRow row : page.rows()) {
      final var line =
          new PortalRowLine(
              font,
              new PortalRowLine.Shown(
                  row,
                  row.overworld().portal().map(portal -> side(portal, portals, grid)),
                  row.nether().portal().map(portal -> side(portal, portals, grid)),
                  () -> pressStar(row.star())),
              grid,
              columnWidth);
      column.addLine(line, line.height() + SPACE_BELOW_LINE);
    }
  }

  private PortalSide.Shown side(Place portal, TabState.Portals portals, PortalGrid grid) {
    final List<SavedPicture> pictures = portals.pictures().getOrDefault(portal, List.of());
    final Optional<PortalPicture> picture =
        grid.hasPictures()
            ? Optional.of(
                new PortalPicture(
                    font, textures, pictures.stream().findFirst().map(SavedPicture::file)))
            : Optional.empty();
    return new PortalSide.Shown(
        portal,
        picture,
        pictures.isEmpty()
            ? Optional.empty()
            : Optional.of(
                () -> sources.pictures().remove(pictures, () -> load(ScreenTab.PORTALS))));
  }

  private void pressStar(PortalRow.Star star) {
    final Instant now = Instant.now();
    if (star.isOn()) {
      star.starred().forEach(place -> sources.store().record(new PortalStar(now, place, false)));
    } else {
      sources.store().record(new PortalStar(now, star.place(), true));
    }
    load(ScreenTab.PORTALS);
  }

  // The narrator reads it with the tab's name.
  private void addAbout(SettingsColumn column, Component about, int columnWidth) {
    column.setMessage(about);
    final var line = new AboutLine(WrappedText.of(font, about, columnWidth));
    column.addLine(line, line.height());
  }

  private void addMemoryOff(SettingsColumn column, TabState.MemoryOff off) {
    final Component title = Component.translatable("mcbi.tab.memory_off.title");
    final Component text = Component.translatable("mcbi.tab.memory_off");
    final Optional<Component> note =
        off.hasMemory()
            ? Optional.empty()
            : Optional.of(Component.translatable("mcbi.tab.memory_off.note"));
    column.setMessage(PageText.join(Stream.concat(Stream.of(title, text), note.stream()).toList()));
    final Button turnOn =
        Button.builder(
                Component.translatable("mcbi.tab.memory_off.turn_on"), button -> turnOnMemory())
            .width(MESSAGE_BUTTON_WIDTH)
            .build();
    addLine(
        column,
        new MessageLine.Message(
            Optional.of(message(title)),
            message(text),
            Optional.of(turnOn),
            note.map(this::message)));
  }

  // Saved at once. Every other changed setting stays unsaved.
  private void turnOnMemory() {
    save.accept(sources.config().current().withJournalEnabled(true));
    draft.takeJournalEnabled();
    states.clear();
    load(shownTab);
    // On a later task, since the press comes from a button of the column this replaces.
    minecraft.schedule(this::rebuildInPlace);
  }

  private void addMessage(SettingsColumn column, Component text) {
    addMessage(column, Optional.empty(), text);
  }

  private void addMessage(SettingsColumn column, Optional<Component> title, Component text) {
    column.setMessage(PageText.join(Stream.concat(title.stream(), Stream.of(text)).toList()));
    addLine(
        column,
        new MessageLine.Message(
            title.map(this::message), message(text), Optional.empty(), Optional.empty()));
  }

  private void addLine(SettingsColumn column, MessageLine.Message message) {
    final var line = new MessageLine(message, layout.getContentHeight());
    column.addLine(line, line.height());
  }

  private WrappedText message(Component text) {
    return WrappedText.of(font, text, Math.min(MESSAGE_WIDTH, width - 2 * COLUMN_SIDE_MARGIN));
  }
}
