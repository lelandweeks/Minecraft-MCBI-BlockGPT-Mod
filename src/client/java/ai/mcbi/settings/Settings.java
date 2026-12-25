package ai.mcbi.settings;

import ai.mcbi.access.FeatureAccess;
import ai.mcbi.account.AccountLink;
import ai.mcbi.config.Config;
import ai.mcbi.config.ConfigState;
import ai.mcbi.estimates.ServerEstimates;
import ai.mcbi.journal.JournalRecorder;
import ai.mcbi.journal.JournalStore;
import ai.mcbi.pictures.PortalPictures;
import ai.mcbi.port.ClientGameCalls;
import ai.mcbi.structures.StructureNames;
import ai.mcbi.sync.WorldSync;
import com.mojang.blaze3d.platform.InputConstants;
import java.time.Duration;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

// Opens the settings screen from /mcbi settings, its key and Mod Menu. Client thread only.
public final class Settings {
  // Chosen: twice the game's usual 5 s, since the message runs to several lines.
  private static final Duration SAVE_FAILED_TOAST_TIME = Duration.ofSeconds(10);
  private static final SystemToast.SystemToastId SAVE_FAILED_TOAST =
      new SystemToast.SystemToastId(SAVE_FAILED_TOAST_TIME.toMillis());

  // Mod Menu builds its entrypoint itself, so it reaches the screen through the instance
  // registered at startup.
  private static Optional<Settings> registered = Optional.empty();

  private final Sources sources;
  private final ConfigState config;
  private final AccountLink account;
  private final WorldSync sync;
  private final KeyMapping openKey;
  private Optional<ScreenTab> waitingTab = Optional.empty();

  public Settings(Sources sources, KeyMapping.Category keys) {
    this.sources = sources;
    this.config = sources.config();
    this.account = sources.account();
    this.sync = sources.sync();
    this.openKey =
        new KeyMapping("key.mcbi.open_settings", InputConstants.UNKNOWN.getValue(), keys);
  }

  public void register() {
    ClientGameCalls.registerKey(openKey);
    ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    account.listen(Settings::showAccountChange);
    sync.listen(Settings::showSyncChange);
    registered = Optional.of(this);
  }

  public void openFromCommand() {
    openAfterChat(ScreenTab.SETTINGS);
  }

  // From a command, whose chat closes after it runs, or an answer, which can arrive while another
  // screen is open.
  public void openAfterChat(ScreenTab tab) {
    waitingTab = Optional.of(tab);
  }

  // For Mod Menu's Configure button, which Mod Menu shows only after the mod has started.
  public static Screen createForModMenu(Screen parent) {
    return registered.orElseThrow().create(Optional.of(parent), ScreenTab.SETTINGS);
  }

  private void tick(Minecraft minecraft) {
    while (openKey.consumeClick()) {
      ClientGameCalls.setScreen(Optional.of(create(Optional.empty(), ScreenTab.SETTINGS)));
    }
    waitingTab.ifPresent(tab -> openWhenFree(minecraft, tab));
  }

  // Waits until the player closes any other screen, so nothing they have open there is lost.
  private void openWhenFree(Minecraft minecraft, ScreenTab tab) {
    final Optional<Screen> screen = ClientGameCalls.screen();
    if (minecraft.level == null) {
      // The player left the world they asked in.
      waitingTab = Optional.empty();
    } else if (screen.orElse(null) instanceof SettingsScreen settings) {
      waitingTab = Optional.empty();
      settings.openTab(tab);
    } else if (screen.isEmpty()) {
      waitingTab = Optional.empty();
      ClientGameCalls.setScreen(Optional.of(create(Optional.empty(), tab)));
    }
  }

  private SettingsScreen create(Optional<Screen> parent, ScreenTab tab) {
    return new SettingsScreen(
        new SettingsScreen.Opening(parent, config.readFile(), tab), this::save, sources);
  }

  // On a later task, since the change may come from a press of the screen's own button.
  private static void showAccountChange() {
    final Minecraft minecraft = Minecraft.getInstance();
    minecraft.schedule(() -> {
      if (ClientGameCalls.screen().orElse(null) instanceof SettingsScreen screen) {
        screen.reload();
      }
    });
  }

  // Runs on the sync thread.
  private static void showSyncChange() {
    Minecraft.getInstance()
        .execute(() -> {
          if (ClientGameCalls.screen().orElse(null) instanceof SettingsScreen screen) {
            screen.refresh();
          }
        });
  }

  // A toast, not chat, since the screen may have been opened from the title screen.
  private void save(Config changed) {
    if (!config.change(changed)) {
      SystemToast.addOrUpdate(
          ClientGameCalls.toasts(),
          SAVE_FAILED_TOAST,
          Component.translatable("mcbi.settings.save_failed.title"),
          Component.translatable("mcbi.settings.save_failed"));
    }
  }

  public record Sources(
      ConfigState config,
      JournalStore store,
      JournalRecorder recorder,
      AccountLink account,
      WorldSync sync,
      FeatureAccess access,
      StructureNames names,
      ServerEstimates estimates,
      PortalPictures pictures) {}
}
