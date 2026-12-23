package ai.mcbi.port;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

// An image the mod draws, until it is closed. Client thread only.
public final class ScreenTexture implements AutoCloseable {
  private final Identifier id;
  private final TextureResources texture;

  // Takes over the image.
  public ScreenTexture(Identifier id, NativeImage image) {
    this.id = id;
    try (image) {
      this.texture = TextureResources.from2dImage(id::toString, image);
    }
    Minecraft.getInstance()
        .getTextureManager()
        .registerProvider(id, new ExternalTextureProvider(texture));
  }

  public Identifier id() {
    return id;
  }

  @Override
  public void close() {
    Minecraft.getInstance().getTextureManager().release(id);
    texture.close();
  }
}
