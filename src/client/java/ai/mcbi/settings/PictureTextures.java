package ai.mcbi.settings;

import ai.mcbi.Mcbi;
import ai.mcbi.journal.JournalStore;
import ai.mcbi.pictures.PictureReader;
import ai.mcbi.port.ScreenTexture;
import com.mojang.blaze3d.platform.NativeImage;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

// The portal pictures the Portals tab shows. Each file is read once, when its row is first drawn.
// The tab opens without waiting for them. Client thread only.
final class PictureTextures implements AutoCloseable {
  private final JournalStore store;
  private final Map<Path, Picture> pictures = new HashMap<>();
  private boolean isClosed;

  PictureTextures(JournalStore store) {
    this.store = store;
  }

  sealed interface Picture {
    record Loading() implements Picture {}

    // A damaged file, or one deleted since the tab opened.
    record Missing() implements Picture {}

    record Loaded(ScreenTexture texture) implements Picture {}
  }

  Picture find(Path file) {
    if (!pictures.containsKey(file)) {
      pictures.put(file, new Picture.Loading());
      load(file);
    }
    return pictures.get(file);
  }

  private void load(Path file) {
    store.run(() -> {
      final Optional<NativeImage> image = PictureReader.read(file);
      Minecraft.getInstance().execute(() -> loaded(file, image));
    });
  }

  private void loaded(Path file, Optional<NativeImage> image) {
    if (isClosed) {
      image.ifPresent(NativeImage::close);
      return;
    }
    final var id =
        Identifier.fromNamespaceAndPath(Mcbi.MOD_ID, "portal-pictures/" + file.getFileName());
    pictures.put(
        file,
        image
            .<Picture>map(shown -> new Picture.Loaded(new ScreenTexture(id, shown)))
            .orElseGet(Picture.Missing::new));
  }

  @Override
  public void close() {
    isClosed = true;
    for (Picture picture : pictures.values()) {
      if (picture instanceof Picture.Loaded loaded) {
        loaded.texture().close();
      }
    }
    pictures.clear();
  }
}
