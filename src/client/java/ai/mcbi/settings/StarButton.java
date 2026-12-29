package ai.mcbi.settings;

import ai.mcbi.portals.PortalRow;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.PlainTextButton;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

// The star at the start of a row's text on the Portals tab. The narrator reads the whole row for
// it.
final class StarButton extends PlainTextButton {
  // The design's.
  private static final int ON_COLOR = 0xFFFFA0;
  private static final int OFF_COLOR = 0xC8C8C8;

  private final Component narrated;

  private StarButton(Font font, Component star, Component narrated, Runnable press) {
    super(0, 0, font.width(star), font.lineHeight, star, button -> press.run(), font);
    this.narrated = narrated;
  }

  static StarButton of(Font font, PortalRow row, Runnable press) {
    final boolean isOn = row.star().isOn();
    final Component star =
        Component.translatable(isOn ? "mcbi.portals.star.on" : "mcbi.portals.star.off")
            .withColor(isOn ? ON_COLOR : OFF_COLOR);
    final Component name =
        row.name()
            .map(place -> Component.translatable("mcbi.portals.star", place))
            .orElseGet(() -> Component.translatable("mcbi.portals.star_this"));
    return new StarButton(
        font,
        star,
        CommonComponents.joinForNarration(
            CommonComponents.optionStatus(name, isOn), PageText.of(row)),
        press);
  }

  @Override
  protected MutableComponent createNarrationMessage() {
    return narrated.copy();
  }
}
