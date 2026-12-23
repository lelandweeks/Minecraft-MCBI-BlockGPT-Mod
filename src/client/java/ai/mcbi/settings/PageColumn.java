package ai.mcbi.settings;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

// A column the player only reads. Like the game's text areas, it takes the focus as a whole: then
// the arrow keys scroll it, and the narrator reads all of it.
final class PageColumn extends SettingsColumn {
  private final Component text;
  private final double scrollStep;
  private boolean isFocused;

  // text is everything the column shows.
  PageColumn(Minecraft minecraft, ColumnSize size, Component text) {
    super(minecraft, size);
    this.text = text;
    this.scrollStep = size.scrollStepHeight();
  }

  @Override
  void addLine(Line line, int height) {
    super.addLine(line, height);
    if (line instanceof PageLine page) {
      page.markWhen(() -> isFocused && minecraft.getLastInputType().isKeyboard());
    }
  }

  @Override
  public boolean isFocused() {
    return isFocused;
  }

  @Override
  public void setFocused(boolean focused) {
    isFocused = focused;
  }

  @Override
  public ComponentPath getCurrentFocusPath() {
    return isFocused ? ComponentPath.leaf(this) : null;
  }

  @Override
  public ComponentPath nextFocusPath(FocusNavigationEvent event) {
    return isFocused ? null : ComponentPath.leaf(this);
  }

  // At its end, an arrow key moves the focus on.
  @Override
  public boolean keyPressed(KeyEvent event) {
    final double before = scrollAmount();
    if (event.isUp()) {
      setScrollAmount(before - scrollStep);
    } else if (event.isDown()) {
      setScrollAmount(before + scrollStep);
    }
    return scrollAmount() != before;
  }

  @Override
  public void updateWidgetNarration(NarrationElementOutput output) {
    output.add(NarratedElementType.TITLE, text);
  }
}
