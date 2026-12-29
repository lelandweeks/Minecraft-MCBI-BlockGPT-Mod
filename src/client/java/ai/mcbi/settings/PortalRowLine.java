package ai.mcbi.settings;

import ai.mcbi.answers.ChatComponents;
import ai.mcbi.answers.ChatText;
import ai.mcbi.journal.Place;
import ai.mcbi.port.Drawing;
import ai.mcbi.portals.PortalRow;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;

// One row of the Portals tab: a box for each portal with one between them that says how they link,
// and under them a star and the text about it. A one-way link has a second line for the way back,
// which the box of the portal it leads to stands beside.
final class PortalRowLine extends SettingsColumn.Line {
  // The sizes, spaces and colors are the design's.
  private static final int BORDER = 1;
  private static final int SIDE_PADDING = 5;
  private static final int SPACE_BELOW_ARROW = 1;
  private static final int MIDDLE_PADDING = 3;
  private static final int PADDING_ABOVE_AND_BELOW = 3;
  private static final int BOX_MIN_HEIGHT = 18;
  private static final int SPACE_BETWEEN_LINES = 5;
  private static final int SPACE_BELOW_BOXES = 2;
  private static final int SPACE_AFTER_STAR = 3;
  private static final int BOX_COLOR = 0xFF1B1B1B;
  private static final int OVERWORLD_BORDER = 0xFF5A5A5A;
  private static final int NETHER_BORDER = 0xFF6B3A9C;
  private static final int BACK_BORDER = 0xFFC98A1E;

  private final PortalGrid grid;
  private final PortalRow row;
  // The side the way back arrives on, and the other one. Of any other row, the Overworld's and the
  // Nether's.
  private final Column start;
  private final Column end;
  private final Middle middle;
  private final Optional<Back> back;
  private final StarButton star;
  private final Optional<WrappedText> details;
  private final Optional<WrappedText> advice;

  PortalRowLine(Font font, Shown shown, PortalGrid grid, int width) {
    this.grid = grid;
    this.row = shown.row();
    final int sideTextWidth = grid.sideWidth() - 2 * (BORDER + SIDE_PADDING);
    final var overworld =
        new Column(
            0,
            OVERWORLD_BORDER,
            side(font, shown.overworld(), sideTextWidth),
            shared(font, row.overworld()));
    final var nether =
        new Column(
            grid.netherLeft(),
            NETHER_BORDER,
            side(font, shown.nether(), sideTextWidth),
            shared(font, row.nether()));
    final boolean isFromNether = row.way() == PortalRow.Way.ONE_WAY_TO_OVERWORLD;
    this.start = isFromNether ? nether : overworld;
    this.end = isFromNether ? overworld : nether;
    this.middle = Middle.of(font, row.way(), grid);
    this.back =
        row.wayBack()
            .map(arrival ->
                new Back(
                    PortalSide.arrival(font, arrival, sideTextWidth),
                    Middle.of(font, row.way().back(), grid)));
    this.star = StarButton.of(font, row, shown.pressStar());
    final int textWidth = width - star.getWidth() - SPACE_AFTER_STAR;
    this.details = row.details().map(text -> wrap(font, text, textWidth));
    this.advice = row.advice().map(text -> wrap(font, text, width));
  }

  int height() {
    return boxesHeight() + SPACE_BELOW_BOXES + detailsHeight() + height(advice);
  }

  // The position the row's star is kept at, which stays the row's own when the star changes.
  Place portal() {
    return row.star().place();
  }

  @Override
  public List<? extends GuiEventListener> children() {
    return buttons();
  }

  @Override
  public List<? extends NarratableEntry> narratables() {
    return buttons();
  }

  // The star first, since every row has one.
  private List<Button> buttons() {
    return Stream.of(
            Stream.of(star), start.side().buttons().stream(), end.side().buttons().stream())
        .<Button>flatMap(buttons -> buttons)
        .toList();
  }

  @Override
  protected void draw(Drawing drawing) {
    final int left = getContentX();
    final int top = getContentY();
    final int bottom = top + boxesHeight();
    final int startBottom = bottom - backHeight() - height(start.shared());
    drawColumn(drawing, start, left, top, startBottom);
    drawColumn(drawing, end, left, top, bottom - height(end.shared()));
    drawMiddle(drawing, middle, left + grid.middleLeft(), top, startBottom);
    if (back.isPresent()) {
      final int backTop = bottom - backBoxHeight();
      final int backLeft = left + start.left();
      drawBox(
          drawing,
          new Box(backLeft, backTop, backLeft + grid.sideWidth(), bottom),
          BACK_BORDER,
          back.get().arrival());
      drawMiddle(drawing, back.get().middle(), left + grid.middleLeft(), backTop, bottom);
    }
    final int detailsTop = bottom + SPACE_BELOW_BOXES;
    star.setPosition(left, detailsTop);
    drawing.widget(star);
    details.ifPresent(text ->
        text.drawLeft(
            drawing, left + star.getWidth() + SPACE_AFTER_STAR, detailsTop, TextStyle.DETAILS));
    advice.ifPresent(
        text -> text.drawLeft(drawing, left, detailsTop + detailsHeight(), TextStyle.ADVICE));
  }

  // The portal's box, and below it which rows share the portal.
  private void drawColumn(Drawing drawing, Column column, int rowLeft, int top, int bottom) {
    final int left = rowLeft + column.left();
    drawBox(
        drawing,
        new Box(left, top, left + grid.sideWidth(), bottom),
        column.border(),
        column.side());
    column.shared().ifPresent(text -> text.drawLeft(drawing, left, bottom, TextStyle.ADVICE));
  }

  // One unit lower than half way, since the font leaves a blank row under its letters.
  private static void drawBox(Drawing drawing, Box box, int border, PortalSide side) {
    drawing.fill(box.left(), box.top(), box.right(), box.bottom(), BOX_COLOR);
    outline(drawing, box, border);
    final int height = box.bottom() - box.top();
    side.draw(
        drawing, (box.left() + box.right()) / 2, box.top() + (height - side.height() + 1) / 2);
  }

  // Beside pictures, the box is only as high as its text and stands half way down the others.
  private void drawMiddle(Drawing drawing, Middle shown, int left, int lineTop, int lineBottom) {
    final int lineHeight = lineBottom - lineTop;
    final int height = grid.hasPictures() ? shown.height() : lineHeight;
    final int top = lineTop + (lineHeight - height) / 2;
    outline(
        drawing,
        new Box(left, top, left + grid.middleWidth(), top + height),
        shown.colors().border());
    int textTop = top + (height - shown.textHeight() + 1) / 2;
    for (WrappedText text : shown.texts()) {
      text.drawCentered(
          drawing,
          left + grid.middleWidth() / 2,
          textTop,
          new TextStyle(shown.colors().text(), true));
      textTop += text.height() + SPACE_BELOW_ARROW;
    }
  }

  private int boxesHeight() {
    final int startHeight =
        Math.max(boxHeight(start.side()), middle.height()) + height(start.shared()) + backHeight();
    return Math.max(startHeight, boxHeight(end.side()) + height(end.shared()));
  }

  // With the space above it.
  private int backHeight() {
    return back.isPresent() ? SPACE_BETWEEN_LINES + backBoxHeight() : 0;
  }

  private int backBoxHeight() {
    return back.map(line -> Math.max(boxHeight(line.arrival()), line.middle().height())).orElse(0);
  }

  private static int boxHeight(PortalSide side) {
    return Math.max(BOX_MIN_HEIGHT, side.height() + 2 * (BORDER + PADDING_ABOVE_AND_BELOW));
  }

  private int detailsHeight() {
    return Math.max(star.getHeight(), height(details));
  }

  private static int height(Optional<WrappedText> text) {
    return text.map(WrappedText::height).orElse(0);
  }

  private static PortalSide side(Font font, Optional<PortalSide.Shown> shown, int width) {
    return shown.map(portal -> PortalSide.of(font, portal, width)).orElseGet(PortalSide::empty);
  }

  private Optional<WrappedText> shared(Font font, PortalRow.Side side) {
    return side.shared().map(text -> wrap(font, text, grid.sideWidth()));
  }

  private static WrappedText wrap(Font font, ChatText text, int width) {
    return WrappedText.of(font, ChatComponents.toComponent(text), width);
  }

  private static void outline(Drawing drawing, Box box, int color) {
    drawing.fill(box.left(), box.top(), box.right(), box.top() + BORDER, color);
    drawing.fill(box.left(), box.bottom() - BORDER, box.right(), box.bottom(), color);
    drawing.fill(box.left(), box.top(), box.left() + BORDER, box.bottom(), color);
    drawing.fill(box.right() - BORDER, box.top(), box.right(), box.bottom(), color);
  }

  // A side is empty where no portal is connected.
  record Shown(
      PortalRow row,
      Optional<PortalSide.Shown> overworld,
      Optional<PortalSide.Shown> nether,
      Runnable pressStar) {}

  // left is from the row's own left edge.
  private record Column(int left, int border, PortalSide side, Optional<WrappedText> shared) {}

  private record Back(PortalSide arrival, Middle middle) {}

  private record Box(int left, int top, int right, int bottom) {}

  // The box between two portals. Beside pictures, the arrow stands above the words.
  private record Middle(List<WrappedText> texts, WayColors colors) {
    static Middle of(Font font, PortalRow.Way way, PortalGrid grid) {
      final int width = grid.middleWidth() - 2 * (BORDER + MIDDLE_PADDING);
      final var texts =
          grid.hasPictures()
              ? Stream.concat(WayText.arrow(way).stream(), Stream.of(WayText.words(way)))
              : Stream.of(WayText.oneLine(way));
      return new Middle(
          texts.map(text -> WrappedText.of(font, text, width)).toList(), WayColors.of(way));
    }

    int height() {
      return textHeight() + 2 * (BORDER + PADDING_ABOVE_AND_BELOW);
    }

    int textHeight() {
      return texts.stream().mapToInt(WrappedText::height).sum()
          + (texts.size() - 1) * SPACE_BELOW_ARROW;
    }
  }

  private record WayColors(int border, int text) {
    private static WayColors of(PortalRow.Way way) {
      return switch (way) {
        case BOTH_WAYS -> new WayColors(0xFF3F7A2A, 0xFFB6F0A0);
        case ONE_WAY_TO_NETHER, ONE_WAY_TO_OVERWORLD, BACK_TO_NETHER, BACK_TO_OVERWORLD ->
            new WayColors(0xFFC98A1E, 0xFFFFD27A);
        case NOT_CONNECTED_TO_NETHER, NOT_CONNECTED_TO_OVERWORLD, NOT_CONNECTED ->
            new WayColors(0xFF7A7A7A, 0xFFE0E0E0);
      };
    }
  }
}
