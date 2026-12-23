package ai.mcbi.port;

import java.util.function.Consumer;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.tabs.Tab;
import net.minecraft.client.gui.layouts.FrameLayout;
import net.minecraft.client.gui.layouts.Layout;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;

// One tab of a TabBar, filled by one widget. place puts the widget where the tabs leave room.
public final class TabPage implements Tab {
  private final Component title;
  private final AbstractWidget content;
  private final Runnable place;

  public TabPage(Component title, AbstractWidget content, Runnable place) {
    this.title = title;
    this.content = content;
    this.place = place;
  }

  @Override
  public Component getTabTitle() {
    return title;
  }

  @Override
  public Component getTabExtraNarration() {
    return content.getMessage();
  }

  @Override
  public void visitChildren(Consumer<AbstractWidget> children) {
    children.accept(content);
  }

  @Override
  public void doLayout(ScreenRectangle area) {
    place.run();
  }

  // The game asks for it to arrange a tab of several widgets.
  @Override
  public Layout getLayout() {
    final var layout = new FrameLayout();
    layout.addChild(content);
    return layout;
  }
}
