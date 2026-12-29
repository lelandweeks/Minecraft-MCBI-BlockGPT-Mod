package ai.mcbi.gametest;

import ai.mcbi.gametest.port.NarratedTitle;
import ai.mcbi.port.ClientGameCalls;
import ai.mcbi.settings.ScreenTab;
import ai.mcbi.settings.Settings;
import ai.mcbi.settings.SettingsScreen;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.TabButton;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;
import net.minecraft.client.gui.navigation.ScreenAxis;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

// The settings screen, opened with /mcbi settings. A row is known by what the narrator reads for
// its button: the row's name and the button's text.
final class SettingsPage {
  static final String STRUCTURE_STACK_SHOWN_ON_SERVERS =
      "mcbi.settings.structure_stack_shown_on_servers";

  private static final InputWithModifiers LEFT_CLICK = new MouseButtonInfo(0, 0);

  private final ClientGameTestContext context;

  private SettingsPage(ClientGameTestContext context) {
    this.context = context;
  }

  // Two pixels to a GUI unit, as in the design's pictures.
  static void resizeWindow(ClientGameTestContext context, int width, int height) {
    context.runOnClient(client -> client.options.guiScale().set(2));
    context.getInput().resizeWindow(width, height);
  }

  static SettingsPage open(ClientGameTestContext context, TestPlayer player) {
    player.type("/mcbi settings");
    return waitForOpen(context);
  }

  // After something else opens it, as an answer does.
  static SettingsPage waitForOpen(ClientGameTestContext context) {
    context.waitForScreen(SettingsScreen.class);
    return new SettingsPage(context);
  }

  // From the title screen, where only Mod Menu opens the settings.
  static SettingsPage openFromTitle(ClientGameTestContext context) {
    context.runOnClient(client ->
        ClientGameCalls.setScreen(
            Optional.of(Settings.createForModMenu(ClientGameCalls.screen().orElseThrow()))));
    context.waitForScreen(SettingsScreen.class);
    return new SettingsPage(context);
  }

  // Clicks the tab, then takes the mouse away so that nothing is highlighted.
  void openTab(ScreenTab tab) {
    final String name = PlayerText.of(tab.nameKey());
    final int scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
    final ScreenRectangle button =
        context.computeOnClient(client -> tabButton(name).getRectangle());
    context
        .getInput()
        .setCursorPos(
            button.getCenterInAxis(ScreenAxis.HORIZONTAL) * scale,
            button.getCenterInAxis(ScreenAxis.VERTICAL) * scale);
    context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
    context.getInput().setCursorPos(0, 0);
  }

  // Waits until the narrator would read a text that matches for the open tab.
  void waitForText(Pattern expected) {
    try {
      context.waitFor(client -> expected.matcher(shownText()).matches());
    } catch (AssertionError error) {
      final String shown = context.computeOnClient(client -> shownText());
      throw new AssertionError("The tab says " + shown + " and not " + expected, error);
    }
  }

  // Moves the focus from the tab into what it shows, and scrolls that with the arrow keys.
  void scrollWithKeys(int presses) {
    for (int i = 0; i <= presses; i++) {
      context.getInput().pressKey(InputConstants.KEY_DOWN);
    }
    context.waitFor(client -> openColumn().orElseThrow().scrollAmount() > 0);
  }

  // Presses a button that stands in a tab without a row of its own.
  void pressAlone(String textKey) {
    final String text = PlayerText.of(textKey);
    context.runOnClient(client ->
        rowButtons().stream()
            .filter(button -> button.getMessage().getString().equals(text))
            .findFirst()
            .orElseThrow(() -> new AssertionError("No button " + text))
            .onPress(LEFT_CLICK));
  }

  // What the narrator reads for each star of the Portals tab, from the top row to the last.
  List<String> stars() {
    return context.computeOnClient(
        client -> starButtons().stream().map(NarratedTitle::of).toList());
  }

  void waitForFirstStar(String shown) {
    context.waitFor(client -> starButtons().getFirst().getMessage().getString().equals(shown));
  }

  void pressLastStar() {
    context.runOnClient(client -> starButtons().getLast().onPress(LEFT_CLICK));
  }

  void escape() {
    context.getInput().pressKey(InputConstants.KEY_ESCAPE);
    context.waitFor(client -> !(ClientGameCalls.screen().orElse(null) instanceof SettingsScreen));
  }

  // Opens the settings, presses the row's button and saves.
  static void change(
      ClientGameTestContext context, TestPlayer player, String nameKey, String shownKey) {
    final SettingsPage page = open(context, player);
    page.press(nameKey, shownKey);
    page.done();
  }

  static String row(String nameKey, String buttonKey) {
    final Component button =
        Component.literal(PlayerText.of("gui.narrate.button", PlayerText.of(buttonKey)));
    return CommonComponents.optionNameValue(Component.literal(PlayerText.of(nameKey)), button)
        .getString();
  }

  // Waits, since a row for the open world shows once its world history has opened.
  void waitForRows(List<String> expected) {
    try {
      context.waitFor(client -> shownRows().equals(expected));
    } catch (AssertionError error) {
      final List<String> shown = context.computeOnClient(client -> shownRows());
      throw new AssertionError("The settings show " + shown + " and not " + expected, error);
    }
  }

  void waitForRow(String nameKey, String shownKey) {
    final String row = row(nameKey, shownKey);
    try {
      context.waitFor(client -> shownRows().contains(row));
    } catch (AssertionError error) {
      final List<String> shown = context.computeOnClient(client -> shownRows());
      throw new AssertionError("The settings show " + shown + " and no " + row, error);
    }
  }

  // shownKey is the text on the button before the press.
  void press(String nameKey, String shownKey) {
    context.runOnClient(client -> rowButton(nameKey, shownKey).onPress(LEFT_CLICK));
  }

  void expectGray(String nameKey, String shownKey) {
    if (context.computeOnClient(client -> rowButton(nameKey, shownKey).active)) {
      throw new AssertionError("The button of " + nameKey + " can be pressed");
    }
  }

  void done() {
    context.clickScreenButton("gui.done");
    context.waitForScreen(null);
  }

  void doneToTitle() {
    context.clickScreenButton("gui.done");
    context.waitForScreen(TitleScreen.class);
  }

  void cancel() {
    context.clickScreenButton("gui.cancel");
    context.waitForScreen(null);
  }

  // Client thread only.
  private static TabButton tabButton(String name) {
    return ClientGameCalls.screen().orElseThrow().children().stream()
        .filter(TabNavigationBar.class::isInstance)
        .flatMap(bar -> ((TabNavigationBar) bar).children().stream())
        .map(TabButton.class::cast)
        .filter(button -> button.getMessage().getString().equals(name))
        .findFirst()
        .orElseThrow(() -> new AssertionError("No tab " + name));
  }

  // Client thread only.
  private static String shownText() {
    return openColumn().map(column -> column.getMessage().getString()).orElse("");
  }

  // Client thread only.
  private static Optional<AbstractSelectionList<?>> openColumn() {
    for (GuiEventListener child : ClientGameCalls.screen().orElseThrow().children()) {
      if (child instanceof AbstractSelectionList<?> column) {
        return Optional.of(column);
      }
    }
    return Optional.empty();
  }

  // Client thread only.
  private static List<String> shownRows() {
    return rowButtons().stream().map(NarratedTitle::of).toList();
  }

  // Client thread only.
  private static List<Button> starButtons() {
    final Set<String> stars =
        Set.of(PlayerText.of("mcbi.portals.star.on"), PlayerText.of("mcbi.portals.star.off"));
    return rowButtons().stream()
        .filter(button -> stars.contains(button.getMessage().getString()))
        .toList();
  }

  // Client thread only.
  private static Button rowButton(String nameKey, String shownKey) {
    final String row = row(nameKey, shownKey);
    return rowButtons().stream()
        .filter(button -> NarratedTitle.of(button).equals(row))
        .findFirst()
        .orElseThrow(() -> new AssertionError("No row " + row + " in " + shownRows()));
  }

  // Top to bottom. The buttons directly on the screen are Cancel and Done. Client thread only.
  private static List<Button> rowButtons() {
    final List<Button> buttons = new ArrayList<>();
    for (GuiEventListener child : ClientGameCalls.screen().orElseThrow().children()) {
      if (child instanceof ContainerEventHandler column) {
        addButtons(column, buttons);
      }
    }
    return buttons;
  }

  private static void addButtons(ContainerEventHandler parent, List<Button> buttons) {
    for (GuiEventListener child : parent.children()) {
      if (child instanceof Button button) {
        buttons.add(button);
      } else if (child instanceof ContainerEventHandler container) {
        addButtons(container, buttons);
      }
    }
  }
}
