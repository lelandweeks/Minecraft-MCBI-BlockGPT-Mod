package ai.mcbi.settings;

import ai.mcbi.answers.ChatComponents;
import ai.mcbi.answers.Position;
import ai.mcbi.journal.Place;
import ai.mcbi.port.Drawing;
import ai.mcbi.portals.PortalRow;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

// What the box of one portal holds on the Portals tab: its picture in a wide window, its position,
// a text about it, and a button that removes the picture. It is empty where no portal is connected.
final class PortalSide {
  // Chosen: as low as the game's button texture stays whole.
  private static final int BUTTON_HEIGHT = 14;
  // The game's space on both sides of a button's text.
  private static final int BUTTON_PADDING = 4;
  // The design's.
  private static final int SPACE_BETWEEN = 2;

  private final Optional<PortalPicture> picture;
  private final List<Styled> texts;
  private final Optional<Button> remove;

  private PortalSide(Optional<PortalPicture> picture, List<Styled> texts, Optional<Button> remove) {
    this.picture = picture;
    this.texts = List.copyOf(texts);
    this.remove = remove;
  }

  static PortalSide empty() {
    return new PortalSide(Optional.empty(), List.of(), Optional.empty());
  }

  static PortalSide of(Font font, Shown shown, int width) {
    final Component position = position(shown.portal());
    return new PortalSide(
        shown.picture(),
        List.of(new Styled(WrappedText.of(font, position, width), TextStyle.VALUE)),
        shown.remove().map(press -> button(font, position, press)));
  }

  static PortalSide arrival(Font font, PortalRow.WayBack back, int width) {
    final Component text = ChatComponents.toComponent(back.text());
    return new PortalSide(
        Optional.empty(),
        List.of(
            new Styled(WrappedText.of(font, position(back.arrival()), width), TextStyle.VALUE),
            new Styled(WrappedText.of(font, text, width), TextStyle.ADVICE)),
        Optional.empty());
  }

  // picture is empty in a narrow window, and remove for a portal without a picture.
  record Shown(Place portal, Optional<PortalPicture> picture, Optional<Runnable> remove) {}

  int height() {
    return (picture.isPresent() ? PortalPicture.HEIGHT + SPACE_BETWEEN : 0)
        + texts.stream().mapToInt(styled -> styled.text().height()).sum()
        + (remove.isPresent() ? SPACE_BETWEEN + BUTTON_HEIGHT : 0);
  }

  void draw(Drawing drawing, int center, int top) {
    int nextTop = top;
    if (picture.isPresent()) {
      picture.get().draw(drawing, center - PortalPicture.WIDTH / 2, nextTop);
      nextTop += PortalPicture.HEIGHT + SPACE_BETWEEN;
    }
    for (Styled styled : texts) {
      styled.text().drawCentered(drawing, center, nextTop, styled.style());
      nextTop += styled.text().height();
    }
    if (remove.isPresent()) {
      final Button button = remove.get();
      button.setPosition(center - button.getWidth() / 2, nextTop + SPACE_BETWEEN);
      drawing.widget(button);
    }
  }

  List<Button> buttons() {
    return remove.stream().toList();
  }

  private static Component position(Place place) {
    return ChatComponents.toComponent(Position.describe(place.x(), place.y(), place.z()));
  }

  private static Button button(Font font, Component position, Runnable press) {
    final Component text = Component.translatable("mcbi.portals.remove_picture");
    return Button.builder(text, button -> press.run())
        .size(font.width(text) + 2 * BUTTON_PADDING, BUTTON_HEIGHT)
        .createNarration(message -> CommonComponents.optionNameValue(position, message.get()))
        .build();
  }

  private record Styled(WrappedText text, TextStyle style) {}
}
