package ai.mcbi.settings;

import ai.mcbi.account.AccountLink;
import ai.mcbi.config.Config;
import ai.mcbi.config.ConfigState;
import ai.mcbi.journal.JournalStatus;
import ai.mcbi.journal.JournalStore;
import com.mojang.blaze3d.platform.InputConstants;
import java.time.Duration;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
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

  private final ConfigState config;
  private final JournalStore store;
  private final AccountLink account;
  private final KeyMapping openKey;

  public Settings(
      ConfigState config, JournalStore store, AccountLink account, KeyMapping.Category keys) {
    this.config = config;
    this.store = store;
    this.account = account;
    this.openKey =
        new KeyMapping("key.mcbi.open_settings", InputConstants.UNKNOWN.getValue(), keys);
  }

  public void register() {
    KeyMappingHelper.registerKeyMapping(openKey);
    ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    account.listen(Settings::showAccountChange);
    registered = Optional.of(this);
  }

  // The chat screen closes after the command runs, so the settings open on a later task.
  public void openFromCommand() {
    final Minecraft minecraft = Minecraft.getInstance();
    minecraft.schedule(() -> minecraft.gui.setScreen(create(Optional.empty())));
  }

  // For Mod Menu's Configure button, which Mod Menu shows only after the mod has started.
  static Screen createForModMenu(Screen parent) {
    return registered.orElseThrow().create(Optional.of(parent));
  }

  private void tick(Minecraft minecraft) {
    while (openKey.consumeClick()) {
      minecraft.gui.setScreen(create(Optional.empty()));
    }
  }

  private SettingsScreen create(Optional<Screen> parent) {
    final var screen = new SettingsScreen(parent, config.readFile(), this::save, account);
    if (config.current().isJournalEnabled()) {
      showWorldCountsWhenKnown(screen);
    }
    return screen;
  }

  // The counts arrive from the journal thread, on a later client task.
  private void showWorldCountsWhenKnown(SettingsScreen screen) {
    final Minecraft minecraft = Minecraft.getInstance();
    store.status(status -> minecraft.execute(() -> showWorldCounts(screen, status)));
  }

  private static void showWorldCounts(SettingsScreen screen, JournalStatus status) {
    if (!(status instanceof JournalStatus.Recording recording)) {
      return;
    }
    final boolean isSinglePlayer = Minecraft.getInstance().getSingleplayerServer() != null;
    screen.showWorldCounts(
        isSinglePlayer
            ? WorldCountsLine.describe(recording.counts())
            : WorldCountsLine.describeOnServer(recording.counts()));
  }

  // On a later task, since the change may come from a press of the screen's own button.
  private static void showAccountChange() {
    final Minecraft minecraft = Minecraft.getInstance();
    minecraft.schedule(() -> {
      if (minecraft.gui.screen() instanceof SettingsScreen screen) {
        screen.showAccountChange();
      }
    });
  }

  // A toast, not chat, since the screen may have been opened from the title screen.
  private void save(Config changed) {
    if (!config.change(changed)) {
      SystemToast.addOrUpdate(
          Minecraft.getInstance().gui.toastManager(),
          SAVE_FAILED_TOAST,
          Component.translatable("mcbi.settings.save_failed.title"),
          Component.translatable("mcbi.settings.save_failed"));
    }
  }
}
