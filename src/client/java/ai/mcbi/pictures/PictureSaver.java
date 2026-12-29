package ai.mcbi.pictures;

import ai.mcbi.Mcbi;
import ai.mcbi.journal.JournalStore;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.time.Instant;

// Scales pictures and saves them in the open world's memory folder, on the journal thread.
final class PictureSaver {
  private static final String TEMPORARY_SUFFIX = ".tmp";

  private final JournalStore store;

  PictureSaver(JournalStore store) {
    this.store = store;
  }

  // Takes over the image.
  void save(Shot shot, NativeImage image) {
    store.run(() -> {
      try (NativeImage small = scale(image)) {
        write(shot, small);
      }
    });
  }

  private static NativeImage scale(NativeImage image) {
    try (image) {
      final PictureSize.Crop crop = PictureSize.crop(image.getWidth(), image.getHeight());
      final var small = new NativeImage(PictureSize.WIDTH, PictureSize.HEIGHT, false);
      image.resizeSubRectTo(crop.left(), crop.top(), crop.width(), crop.height(), small);
      return small;
    }
  }

  // Written beside the file and moved over it, so a crash never leaves half a picture.
  private static void write(Shot shot, NativeImage image) {
    final var folder = new PictureFolder(shot.worldFolder());
    final Path file = folder.fileAt(shot.portal().middle());
    final Path temporary = file.resolveSibling(file.getFileName() + TEMPORARY_SUFFIX);
    try {
      Files.createDirectories(file.getParent());
      image.writeToFile(temporary);
      Files.setLastModifiedTime(temporary, FileTime.from(shot.takenAt()));
      Files.move(
          temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      deleteDamaged(folder, file, shot.portal());
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not save a portal picture in {}", file.getParent(), exception);
    }
  }

  // A portal gets a picture only while it has none, so any other file of it cannot be read.
  private static void deleteDamaged(PictureFolder folder, Path newest, PortalBox portal)
      throws IOException {
    for (SavedPicture picture : folder.list()) {
      if (!picture.file().equals(newest) && portal.touches(picture.position())) {
        Files.delete(picture.file());
      }
    }
  }

  record Shot(Path worldFolder, PortalBox portal, Instant takenAt) {}
}
