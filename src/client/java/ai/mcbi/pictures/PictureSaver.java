package ai.mcbi.pictures;

import ai.mcbi.Mcbi;
import ai.mcbi.journal.JournalStore;
import ai.mcbi.journal.Place;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

// Scales pictures and saves them in the open world's memory folder, on the journal thread. The
// public methods are called on the client thread.
final class PictureSaver {
  private static final String TEMPORARY_SUFFIX = ".tmp";

  private final JournalStore store;
  // Pictures saved only if the player goes through their portal. Journal thread only.
  private final Map<PortalBox, Taken> held = new HashMap<>();

  PictureSaver(JournalStore store) {
    this.store = store;
  }

  // Takes over the image.
  void save(Shot shot, NativeImage image, Place position) {
    store.run(() -> {
      try (Taken taken = scale(shot, image)) {
        write(taken, position);
      }
    });
  }

  // Takes over the image, as save does.
  void hold(Shot shot, NativeImage image) {
    store.run(() -> {
      final Taken replaced = held.put(shot.portal(), scale(shot, image));
      if (replaced != null) {
        replaced.close();
      }
    });
  }

  void saveHeld(PortalBox portal, Place position) {
    store.run(() -> {
      final Taken taken = held.remove(portal);
      if (taken != null) {
        try (taken) {
          write(taken, position);
        }
      }
    });
  }

  void drop(PortalBox portal) {
    store.run(() -> {
      final Taken taken = held.remove(portal);
      if (taken != null) {
        taken.close();
      }
    });
  }

  void dropAll() {
    store.run(() -> {
      held.values().forEach(Taken::close);
      held.clear();
    });
  }

  private static Taken scale(Shot shot, NativeImage image) {
    try (image) {
      final PictureSize.Crop crop = PictureSize.crop(image.getWidth(), image.getHeight());
      final var small = new NativeImage(PictureSize.WIDTH, PictureSize.HEIGHT, false);
      image.resizeSubRectTo(crop.left(), crop.top(), crop.width(), crop.height(), small);
      return new Taken(shot, small);
    }
  }

  // Held pictures of the same portal are older and dropped. Written beside the file and moved over
  // it, so a crash never leaves half a picture.
  private void write(Taken taken, Place position) {
    held.keySet().stream().filter(portal -> portal.touches(position)).toList().forEach(this::drop);
    final var folder = new PictureFolder(taken.shot().worldFolder());
    final Path file = folder.fileAt(position);
    final Path temporary = file.resolveSibling(file.getFileName() + TEMPORARY_SUFFIX);
    try {
      Files.createDirectories(file.getParent());
      taken.image().writeToFile(temporary);
      Files.setLastModifiedTime(temporary, FileTime.from(taken.shot().takenAt()));
      Files.move(
          temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      deleteOlder(folder, file, taken.shot().portal());
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not save a portal picture in {}", file.getParent(), exception);
    }
  }

  // The player may have stood elsewhere in the portal for the last picture.
  private static void deleteOlder(PictureFolder folder, Path newest, PortalBox portal)
      throws IOException {
    for (SavedPicture picture : folder.list()) {
      if (!picture.file().equals(newest) && portal.touches(picture.position())) {
        Files.delete(picture.file());
      }
    }
  }

  record Shot(Path worldFolder, PortalBox portal, Instant takenAt) {}

  private record Taken(Shot shot, NativeImage image) implements AutoCloseable {
    @Override
    public void close() {
      image.close();
    }
  }
}
