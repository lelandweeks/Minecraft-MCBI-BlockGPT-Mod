package ai.mcbi.port;

import java.util.List;
import net.minecraft.client.gui.components.tabs.TabManager;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;

// The game's own bar of tabs across the top of a screen.
public record TabBar(TabNavigationBar widget) {
  public static TabBar create(TabManager manager, int width, List<TabPage> pages) {
    final TabNavigationBar bar =
        TabNavigationBar.builder(manager, width).addTabs(pages.toArray(new TabPage[0])).build();
    bar.arrangeElements();
    return new TabBar(bar);
  }

  public int bottom() {
    return widget.getRectangle().bottom();
  }
}
