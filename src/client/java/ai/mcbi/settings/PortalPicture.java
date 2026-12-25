package ai.mcbi.settings;

import ai.mcbi.port.Drawing;
import java.nio.file.Path;
import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

// The picture of a portal in its box on the Portals tab, or "No picture yet".
final class PortalPicture {
  // The sizes and colors are the design's, which has the picture half a unit higher.
  static final int WIDTH = 104;
  static final int HEIGHT = 58;
  private static final int EMPTY_COLOR = 0xFF111111;
  private static final TextStyle EMPTY_TEXT = new TextStyle(0xFFA8A8A8, false);

  private final PictureTextures textures;
  private final Optional<Path> file;
  private final WrappedText noPicture;

  PortalPicture(Font font, PictureTextures textures, Optional<Path> file) {
    this.textures = textures;
    this.file = file;
    this.noPicture = WrappedText.of(font, Component.translatable("mcbi.portals.no_picture"), WIDTH);
  }

  void draw(Drawing drawing, int left, int top) {
    final PictureTextures.Picture picture =
        file.map(textures::find).orElseGet(PictureTextures.Picture.Missing::new);
    if (picture instanceof PictureTextures.Picture.Loaded loaded) {
      drawing.picture(loaded.texture().id(), left, top, left + WIDTH, top + HEIGHT);
      return;
    }
    drawing.fill(left, top, left + WIDTH, top + HEIGHT, EMPTY_COLOR);
    if (picture instanceof PictureTextures.Picture.Missing) {
      noPicture.drawCentered(
          drawing, left + WIDTH / 2, top + (HEIGHT - noPicture.height() + 1) / 2, EMPTY_TEXT);
    }
  }
}
