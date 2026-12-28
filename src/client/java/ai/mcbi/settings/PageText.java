package ai.mcbi.settings;

import ai.mcbi.answers.ChatComponents;
import ai.mcbi.answers.DimensionNames;
import ai.mcbi.answers.Position;
import ai.mcbi.journal.Place;
import ai.mcbi.portals.PortalRow;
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

  static Component of(PortalRow row) {
    final List<Component> texts = new ArrayList<>();
    addSide(texts, row.overworld());
    texts.add(WayText.oneLine(row.way()));
    addSide(texts, row.nether());
    row.wayBack()
        .ifPresent(back -> {
          texts.add(WayText.oneLine(row.way().back()));
          texts.add(position(back.arrival()));
          texts.add(ChatComponents.toComponent(back.text()));
        });
    row.details().map(ChatComponents::toComponent).ifPresent(texts::add);
    row.advice().map(ChatComponents::toComponent).ifPresent(texts::add);
    return join(texts);
  }

  private static void addSide(List<Component> texts, PortalRow.Side side) {
    side.portal().map(PageText::position).ifPresent(texts::add);
    side.shared().map(ChatComponents::toComponent).ifPresent(texts::add);
  }

  private static Component position(Place place) {
    return CommonComponents.optionNameValue(
        ChatComponents.toComponent(DimensionNames.label(place.dimension())),
        ChatComponents.toComponent(Position.describe(place.x(), place.y(), place.z())));
  }

  static Component join(List<Component> texts) {
    return CommonComponents.joinForNarration(texts.toArray(Component[]::new));
  }
}
