package ai.mcbi.settings;

import ai.mcbi.port.Drawing;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;

// A tab with nothing to list: a title, text, a button and a note, in the middle of the tab.
final class MessageLine extends SettingsColumn.Line {
  // The design's.
  private static final int SPACE_BETWEEN = 7;

  private final Message message;
  private final int topSpace;

  // availableHeight is the height of the tab.
  MessageLine(Message message, int availableHeight) {
    this.message = message;
    this.topSpace = Math.max(0, (availableHeight - textHeight()) / 2);
  }

  int height() {
    return topSpace + textHeight();
  }

  private int textHeight() {
    return message.title().map(MessageLine::heightWithSpace).orElse(0)
        + message.text().height()
        + message.button().map(button -> SPACE_BETWEEN + button.getHeight()).orElse(0)
        + message.note().map(MessageLine::heightWithSpace).orElse(0);
  }

  private static int heightWithSpace(WrappedText text) {
    return text.height() + SPACE_BETWEEN;
  }

  @Override
  protected void draw(Drawing drawing) {
    final int center = getContentX() + getContentWidth() / 2;
    int top = getContentY() + topSpace;
    if (message.title().isPresent()) {
      message.title().get().drawCentered(drawing, center, top, TextStyle.TITLE);
      top += heightWithSpace(message.title().get());
    }
    message.text().drawCentered(drawing, center, top, TextStyle.ABOUT);
    top += message.text().height() + SPACE_BETWEEN;
    if (message.button().isPresent()) {
      final Button button = message.button().get();
      button.setX(center - button.getWidth() / 2);
      button.setY(top);
      drawing.widget(button);
      top += button.getHeight() + SPACE_BETWEEN;
    }
    if (message.note().isPresent()) {
      message.note().get().drawCentered(drawing, center, top, TextStyle.NOTE);
    }
  }

  @Override
  public List<? extends GuiEventListener> children() {
    return message.button().stream().toList();
  }

  @Override
  public List<? extends NarratableEntry> narratables() {
    return message.button().stream().toList();
  }

  record Message(
      Optional<WrappedText> title,
      WrappedText text,
      Optional<Button> button,
      Optional<WrappedText> note) {}
}
