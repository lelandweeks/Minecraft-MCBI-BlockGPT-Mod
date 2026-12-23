package ai.mcbi.settings;

import ai.mcbi.answers.ChatComponents;
import ai.mcbi.answers.ChatText;
import ai.mcbi.answers.Position;
import ai.mcbi.journal.Place;
import ai.mcbi.port.Drawing;
import ai.mcbi.portals.PortalRow;
import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

// One link of the Portals tab: three boxes, and the text about it under them.
final class PortalRowLine extends PageLine {
  // The sizes, spaces and colors are the design's.
  private static final int BORDER = 1;
  private static final int SIDE_PADDING = 5;
  private static final int MIDDLE_PADDING = 3;
  private static final int PADDING_ABOVE_AND_BELOW = 3;
  private static final int BOX_MIN_HEIGHT = 18;
  private static final int SPACE_BELOW_BOXES = 2;
  private static final int BOX_COLOR = 0xFF1B1B1B;
  private static final int OVERWORLD_BORDER = 0xFF5A5A5A;
  private static final int NETHER_BORDER = 0xFF6B3A9C;

  private final PortalGrid grid;
  private final WrappedText overworld;
  private final WrappedText middle;
  private final WrappedText nether;
  private final WayColors colors;
  private final WrappedText details;
  private final Optional<WrappedText> advice;

  PortalRowLine(Font font, PortalRow row, PortalGrid grid, int width) {
    this.grid = grid;
    this.overworld = side(font, row.overworld(), grid);
    this.middle =
        WrappedText.of(
            font,
            Component.translatable(row.way().langKey()),
            grid.middleWidth() - 2 * (BORDER + MIDDLE_PADDING));
    this.nether = side(font, row.nether(), grid);
    this.colors = WayColors.of(row.way());
    this.details = text(font, row.details(), width);
    this.advice = row.advice().map(advised -> text(font, advised, width));
  }

  int height() {
    return boxHeight()
        + SPACE_BELOW_BOXES
        + details.height()
        + advice.map(WrappedText::height).orElse(0);
  }

  @Override
  protected void drawText(Drawing drawing) {
    final int left = getContentX();
    final int top = getContentY();
    final int bottom = top + boxHeight();
    final int netherLeft = left + grid.netherLeft();
    box(drawing, new Box(left, top, left + grid.sideWidth(), bottom), OVERWORLD_BORDER);
    box(drawing, new Box(netherLeft, top, netherLeft + grid.sideWidth(), bottom), NETHER_BORDER);
    final int textLeft = BORDER + SIDE_PADDING;
    overworld.drawLeft(drawing, left + textLeft, centered(top, overworld), TextStyle.VALUE);
    nether.drawLeft(drawing, netherLeft + textLeft, centered(top, nether), TextStyle.VALUE);
    final int middleLeft = left + grid.middleLeft();
    outline(
        drawing,
        new Box(middleLeft, top, middleLeft + grid.middleWidth(), bottom),
        colors.border());
    middle.drawCentered(
        drawing,
        middleLeft + grid.middleWidth() / 2,
        centered(top, middle),
        new TextStyle(colors.text(), true));
    final int detailsTop = bottom + SPACE_BELOW_BOXES;
    details.drawLeft(drawing, left, detailsTop, TextStyle.DETAILS);
    advice.ifPresent(
        text -> text.drawLeft(drawing, left, detailsTop + details.height(), TextStyle.ADVICE));
  }

  private int boxHeight() {
    final int textHeight = Math.max(middle.height(), Math.max(overworld.height(), nether.height()));
    return Math.max(BOX_MIN_HEIGHT, textHeight + 2 * (BORDER + PADDING_ABOVE_AND_BELOW));
  }

  // One unit lower than half way, since the font leaves a blank row under its letters.
  private int centered(int top, WrappedText text) {
    return top + (boxHeight() - text.height() + 1) / 2;
  }

  private static WrappedText side(Font font, Place place, PortalGrid grid) {
    return text(
        font,
        Position.describe(place.x(), place.y(), place.z()),
        grid.sideWidth() - 2 * (BORDER + SIDE_PADDING));
  }

  private static WrappedText text(Font font, ChatText text, int width) {
    return WrappedText.of(font, ChatComponents.toComponent(text), width);
  }

  private static void box(Drawing drawing, Box box, int border) {
    drawing.fill(box.left(), box.top(), box.right(), box.bottom(), BOX_COLOR);
    outline(drawing, box, border);
  }

  private static void outline(Drawing drawing, Box box, int color) {
    drawing.fill(box.left(), box.top(), box.right(), box.top() + BORDER, color);
    drawing.fill(box.left(), box.bottom() - BORDER, box.right(), box.bottom(), color);
    drawing.fill(box.left(), box.top(), box.left() + BORDER, box.bottom(), color);
    drawing.fill(box.right() - BORDER, box.top(), box.right(), box.bottom(), color);
  }

  private record Box(int left, int top, int right, int bottom) {}

  private record WayColors(int border, int text) {
    private static WayColors of(PortalRow.Way way) {
      return switch (way) {
        case BOTH_WAYS -> new WayColors(0xFF3F7A2A, 0xFFB6F0A0);
        case ONE_WAY_TO_NETHER, ONE_WAY_TO_OVERWORLD -> new WayColors(0xFFC98A1E, 0xFFFFD27A);
        case NOT_KNOWN_TO_NETHER, NOT_KNOWN_TO_OVERWORLD -> new WayColors(0xFF7A7A7A, 0xFFE0E0E0);
      };
    }
  }
}
