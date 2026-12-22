package ai.mcbi.gametest;

import ai.mcbi.gametest.port.NarratedTitle;
import ai.mcbi.port.ClientGameCalls;
import ai.mcbi.settings.SettingsScreen;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

// The settings screen, opened with /mcbi settings. A row is known by what the narrator reads for
// its button: the row's name and the button's text.
final class SettingsPage {
  private static final InputWithModifiers LEFT_CLICK = new MouseButtonInfo(0, 0);

  private final ClientGameTestContext context;

  private SettingsPage(ClientGameTestContext context) {
    this.context = context;
  }

  static SettingsPage open(ClientGameTestContext context, TestPlayer player) {
    player.type("/mcbi settings");
    context.waitForScreen(SettingsScreen.class);
    return new SettingsPage(context);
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

  // Waits, since a row for the open world shows once its world memory has opened.
  void waitForRows(List<String> expected) {
    try {
      context.waitFor(client -> shownRows().equals(expected));
    } catch (AssertionError error) {
      final List<String> shown = context.computeOnClient(client -> shownRows());
      throw new AssertionError("The settings show " + shown + " and not " + expected, error);
    }
  }

  // shownKey is the text on the button before the press.
  void press(String nameKey, String shownKey) {
    final String row = row(nameKey, shownKey);
    context.runOnClient(client ->
        rowButtons().stream()
            .filter(button -> NarratedTitle.of(button).equals(row))
            .findFirst()
            .orElseThrow(() -> new AssertionError("No row " + row + " in " + shownRows()))
            .onPress(LEFT_CLICK));
  }

  void done() {
    context.clickScreenButton("gui.done");
    context.waitForScreen(null);
  }

  void cancel() {
    context.clickScreenButton("gui.cancel");
    context.waitForScreen(null);
  }

  // Client thread only.
  private static List<String> shownRows() {
    return rowButtons().stream().map(NarratedTitle::of).toList();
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
