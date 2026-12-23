package ai.mcbi.port;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

// An image the mod draws, until it is closed. Client thread only.
public final class ScreenTexture implements AutoCloseable {
  private final Identifier id;

  // Takes over the image.
  public ScreenTexture(Identifier id, NativeImage image) {
    this.id = id;
    Minecraft.getInstance()
        .getTextureManager()
        .register(id, new DynamicTexture(id::toString, image));
  }

  public Identifier id() {
    return id;
  }

  @Override
  public void close() {
    Minecraft.getInstance().getTextureManager().release(id);
  }
}
