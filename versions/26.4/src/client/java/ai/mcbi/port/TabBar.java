package ai.mcbi.port;

import java.util.List;
import net.minecraft.client.gui.components.tabs.MenuTabBar;
import net.minecraft.client.gui.components.tabs.TabManager;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;

// The game's own bar of tabs across the top of a screen.
public record TabBar(TabNavigationBar widget) {
  public static TabBar create(TabManager manager, int width, List<TabPage> pages) {
    final MenuTabBar.Builder builder = MenuTabBar.builder(manager, width);
    pages.forEach(page -> builder.addTab(page.title(), page));
    final TabNavigationBar bar = builder.build();
    bar.arrangeElements(width);
    return new TabBar(bar);
  }

  public int bottom() {
    return widget.getRectangle().bottom();
  }
}
