package ai.mcbi.settings;

import ai.mcbi.answers.ChatComponents;
import ai.mcbi.answers.Position;
import ai.mcbi.journal.Place;
import ai.mcbi.port.Drawing;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

// What the box of one portal holds on the Portals tab: its picture in a wide window, its position,
// and a button that removes the picture.
final class PortalSide {
  // Chosen: as low as the game's button texture stays whole.
  private static final int BUTTON_HEIGHT = 14;
  // The game's space on both sides of a button's text.
  private static final int BUTTON_PADDING = 4;
  // The design's.
  private static final int SPACE_BETWEEN = 2;

  private final Optional<PortalPicture> picture;
  private final WrappedText position;
  private final Optional<Button> remove;

  private PortalSide(
      Optional<PortalPicture> picture, WrappedText position, Optional<Button> remove) {
    this.picture = picture;
    this.position = position;
    this.remove = remove;
  }

  static PortalSide of(Font font, Shown shown, int width) {
    final Place place = shown.portal();
    final Component position =
        ChatComponents.toComponent(Position.describe(place.x(), place.y(), place.z()));
    return new PortalSide(
        shown.picture(),
        WrappedText.of(font, position, width),
        shown.remove().map(press -> button(font, position, press)));
  }

  // picture is empty in a narrow window, and remove for a portal without a picture.
  record Shown(Place portal, Optional<PortalPicture> picture, Optional<Runnable> remove) {}

  int height() {
    return (picture.isPresent() ? PortalPicture.HEIGHT + SPACE_BETWEEN : 0)
        + position.height()
        + (remove.isPresent() ? SPACE_BETWEEN + BUTTON_HEIGHT : 0);
  }

  void draw(Drawing drawing, int center, int top) {
    int nextTop = top;
    if (picture.isPresent()) {
      picture.get().draw(drawing, center - PortalPicture.WIDTH / 2, nextTop);
      nextTop += PortalPicture.HEIGHT + SPACE_BETWEEN;
    }
    position.drawCentered(drawing, center, nextTop, TextStyle.VALUE);
    nextTop += position.height() + SPACE_BETWEEN;
    if (remove.isPresent()) {
      final Button button = remove.get();
      button.setPosition(center - button.getWidth() / 2, nextTop);
      drawing.widget(button);
    }
  }

  List<Button> buttons() {
    return remove.stream().toList();
  }

  private static Button button(Font font, Component position, Runnable press) {
    final Component text = Component.translatable("mcbi.portals.remove_picture");
    return Button.builder(text, button -> press.run())
        .size(font.width(text) + 2 * BUTTON_PADDING, BUTTON_HEIGHT)
        .createNarration(message -> CommonComponents.optionNameValue(position, message.get()))
        .build();
  }
}
