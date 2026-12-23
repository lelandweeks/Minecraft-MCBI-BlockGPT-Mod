package ai.mcbi.settings;

import ai.mcbi.answers.ChatComponents;
import ai.mcbi.yourworld.StatGroup;
import ai.mcbi.yourworld.StatLine;
import ai.mcbi.yourworld.WorldPage;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

// What the narrator reads of a tab.
final class PageText {
  private PageText() {}

  static Component of(WorldPage page) {
    final List<Component> texts =
        new ArrayList<>(List.of(ChatComponents.toComponent(page.about())));
    for (StatGroup group : page.oneColumn()) {
      texts.add(Component.translatable(group.headingKey()));
      for (StatLine line : group.lines()) {
        texts.add(
            CommonComponents.optionNameValue(
                ChatComponents.toComponent(line.label()),
                ChatComponents.toComponent(line.value())));
      }
    }
    return join(texts);
  }

  static Component join(List<Component> texts) {
    return CommonComponents.joinForNarration(texts.toArray(Component[]::new));
  }
}
