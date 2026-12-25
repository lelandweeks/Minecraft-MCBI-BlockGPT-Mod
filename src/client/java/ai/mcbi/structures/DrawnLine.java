package ai.mcbi.structures;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;

// A line of the corner, wrapped and measured ahead of time, so a frame only draws.
public record DrawnLine(List<String> rows, Optional<ItemStack> icon, int color, int width) {
  // The game draws item icons 16 pixels square.
  private static final int ICON_SIZE = 16;

  // Chosen: room between an icon and its text.
  private static final int ICON_GAP = 4;

  static final int TEXT_LEFT = ICON_SIZE + ICON_GAP;

  // Centers the first row's 8-pixel letters on the 16-pixel icon.
  static final int TEXT_TOP = 4;

  // Chosen: one pixel between rows.
  static final int ROW_HEIGHT = 10;

  // Chosen: two pixels between lines so icons never touch.
  private static final int SPACE_BELOW = 2;

  // Chosen: a short word fits, so a tiny window does not get a letter a row.
  private static final int MIN_TEXT_WIDTH = 40;

  public DrawnLine {
    rows = List.copyOf(rows);
  }

  // Client thread only.
  static DrawnLine of(Font font, CornerLine line, int maxWidth) {
    final int textWidth = Math.max(MIN_TEXT_WIDTH, maxWidth - TEXT_LEFT);
    final List<String> rows = new ArrayList<>();
    for (String text : line.texts()) {
      font.getSplitter()
          .splitLines(
              text,
              textWidth,
              Style.EMPTY,
              false,
              (style, start, end) -> rows.add(text.substring(start, end)));
    }
    final int widest = rows.stream().mapToInt(font::width).max().orElse(0);
    return new DrawnLine(rows, line.icon(), line.color(), TEXT_LEFT + widest);
  }

  int height() {
    return Math.max(ICON_SIZE, TEXT_TOP + rows.size() * ROW_HEIGHT) + SPACE_BELOW;
  }
}
