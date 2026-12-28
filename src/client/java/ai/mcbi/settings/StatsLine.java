package ai.mcbi.settings;

import ai.mcbi.answers.ChatComponents;
import ai.mcbi.port.Drawing;
import ai.mcbi.yourworld.StatGroup;
import ai.mcbi.yourworld.StatLine;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

// The groups of the World history tab, in one column or in two side by side.
final class StatsLine extends PageLine {
  // The spaces are the design's.
  private static final int SPACE_BETWEEN_COLUMNS = 20;
  private static final int SPACE_BETWEEN_GROUPS = 7;
  private static final int SPACE_BELOW_HEADING = 3;
  private static final int SPACE_BETWEEN_ROWS = 2;
  private static final int LABEL_TO_VALUE_GAP = 4;
  // The design gives a label 58 % of its column when the two do not fit on one line.
  private static final double LABEL_SHARE = 0.58;

  private final List<List<Group>> columns;
  private final int columnWidth;

  // columns is not empty.
  StatsLine(Font font, List<List<StatGroup>> columns, int width) {
    this.columnWidth = (width - SPACE_BETWEEN_COLUMNS * (columns.size() - 1)) / columns.size();
    this.columns =
        columns.stream()
            .map(groups ->
                groups.stream().map(group -> Group.lay(font, group, columnWidth)).toList())
            .toList();
  }

  int height() {
    return columns.stream().mapToInt(StatsLine::height).max().orElse(0);
  }

  private static int height(List<Group> groups) {
    return groups.stream().mapToInt(group -> group.height() + SPACE_BETWEEN_GROUPS).sum();
  }

  @Override
  protected void drawText(Drawing drawing) {
    int left = getContentX();
    for (List<Group> groups : columns) {
      int top = getContentY();
      for (Group group : groups) {
        group.draw(drawing, left, top, columnWidth);
        top += group.height() + SPACE_BETWEEN_GROUPS;
      }
      left += columnWidth + SPACE_BETWEEN_COLUMNS;
    }
  }

  private record Group(WrappedText heading, List<Row> rows) {
    private static Group lay(Font font, StatGroup group, int width) {
      final List<Row> rows =
          group.lines().stream().map(line -> Row.lay(font, line, width)).toList();
      return new Group(
          WrappedText.of(font, Component.translatable(group.headingKey()), width), rows);
    }

    private int height() {
      return heading.height()
          + SPACE_BELOW_HEADING
          + rows.stream().mapToInt(row -> row.height() + SPACE_BETWEEN_ROWS).sum();
    }

    private void draw(Drawing drawing, int left, int top, int width) {
      heading.drawLeft(drawing, left, top, TextStyle.HEADING);
      int rowTop = top + heading.height() + SPACE_BELOW_HEADING;
      for (Row row : rows) {
        row.label().drawLeft(drawing, left, rowTop, TextStyle.LABEL);
        row.value().drawRight(drawing, left + width, rowTop, TextStyle.VALUE);
        rowTop += row.height() + SPACE_BETWEEN_ROWS;
      }
    }
  }

  private record Row(WrappedText label, WrappedText value) {
    private static Row lay(Font font, StatLine line, int width) {
      final Component label = ChatComponents.toComponent(line.label());
      final Component value = ChatComponents.toComponent(line.value());
      final int leftOfValue = width - LABEL_TO_VALUE_GAP - font.width(value);
      final int labelWidth =
          font.width(label) <= leftOfValue
              ? leftOfValue
              : (int) (width * LABEL_SHARE) - LABEL_TO_VALUE_GAP;
      return new Row(
          WrappedText.of(font, label, labelWidth),
          WrappedText.of(font, value, width - labelWidth - LABEL_TO_VALUE_GAP));
    }

    private int height() {
      return Math.max(label.height(), value.height());
    }
  }
}
