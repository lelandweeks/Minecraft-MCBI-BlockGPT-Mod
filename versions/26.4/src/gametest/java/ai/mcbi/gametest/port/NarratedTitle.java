package ai.mcbi.gametest.port;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarrationThunk;
import net.minecraft.client.gui.narration.NarrationTrigger;

// What the narrator reads first for a widget.
public final class NarratedTitle implements NarrationElementOutput {
  private final StringBuilder title = new StringBuilder();

  private NarratedTitle() {}

  // Client thread only.
  public static String of(AbstractWidget widget) {
    final var narrated = new NarratedTitle();
    widget.updateNarration(narrated);
    return narrated.title.toString();
  }

  @Override
  public void add(NarratedElementType type, NarrationThunk<?> contents) {
    if (type == NarratedElementType.TITLE) {
      contents.getText(title::append);
    }
  }

  @Override
  public NarrationElementOutput nest() {
    return this;
  }

  @Override
  public NarrationTrigger narrationTrigger() {
    return NarrationTrigger.SYSTEM;
  }
}
