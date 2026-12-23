package ai.mcbi.settings;

import ai.mcbi.port.Drawing;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

// "Overworld" and "Nether" above the two sides of the links.
final class PortalHeadingLine extends PageLine {
  private final WrappedText overworld;
  private final WrappedText nether;
  private final PortalGrid grid;

  PortalHeadingLine(Font font, PortalGrid grid) {
    this.overworld = heading(font, "mcbi.dimension.label.overworld", grid);
    this.nether = heading(font, "mcbi.dimension.label.the_nether", grid);
    this.grid = grid;
  }

  int height() {
    return Math.max(overworld.height(), nether.height());
  }

  @Override
  protected void drawText(Drawing drawing) {
    overworld.drawLeft(drawing, getContentX(), getContentY(), TextStyle.HEADING);
    nether.drawLeft(drawing, getContentX() + grid.netherLeft(), getContentY(), TextStyle.HEADING);
  }

  private static WrappedText heading(Font font, String key, PortalGrid grid) {
    return WrappedText.of(font, Component.translatable(key), grid.sideWidth());
  }
}
