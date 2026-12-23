package ai.mcbi.settings;

import java.util.List;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

// What the narrator reads of a tab.
final class PageText {
  private PageText() {}

  static Component join(List<Component> texts) {
    return CommonComponents.joinForNarration(texts.toArray(Component[]::new));
  }
}
