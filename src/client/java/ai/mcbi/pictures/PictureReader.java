package ai.mcbi.pictures;

import ai.mcbi.Mcbi;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

public final class PictureReader {
  private PictureReader() {}

  // Empty for a damaged file, or one deleted since it was listed. The caller closes the image.
  public static Optional<NativeImage> read(Path file) {
    try (InputStream stream = Files.newInputStream(file)) {
      final NativeImage image = NativeImage.read(stream);
      if (image.getWidth() == PictureSize.WIDTH && image.getHeight() == PictureSize.HEIGHT) {
        return Optional.of(image);
      }
      image.close();
      Mcbi.LOGGER.warn("The portal picture {} does not have the size the mod saves", file);
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not read the portal picture {}", file, exception);
    }
    return Optional.empty();
  }
}
