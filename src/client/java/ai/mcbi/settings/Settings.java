package ai.mcbi.settings;

import ai.mcbi.access.FeatureAccess;
import ai.mcbi.config.Config;
import ai.mcbi.config.ConfigState;
import ai.mcbi.journal.JournalStatus;
import ai.mcbi.journal.JournalStore;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

// Opens the settings screen from /mcbi settings, its key and Mod Menu. Client thread only.
public final class Settings {
  // Mod Menu builds its entrypoint itself, so it reaches the screen through the instance
  // registered at startup.
  private static Optional<Settings> registered = Optional.empty();

  private final ConfigState config;
  private final JournalStore store;
  private final FeatureAccess access;
  private final KeyMapping openKey;

  public Settings(
      ConfigState config, JournalStore store, FeatureAccess access, KeyMapping.Category keys) {
    this.config = config;
    this.store = store;
    this.access = access;
    this.openKey =
        new KeyMapping("key.mcbi.open_settings", InputConstants.UNKNOWN.getValue(), keys);
  }

  public void register() {
    KeyMappingHelper.registerKeyMapping(openKey);
    ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    registered = Optional.of(this);
  }

  // The chat screen closes after the command runs, so the settings open on a later task.
  public void openFromCommand() {
    final Minecraft minecraft = Minecraft.getInstance();
    if (!access.isAllowed()) {
      sayNotAllowed(minecraft);
      return;
    }
    minecraft.schedule(() -> minecraft.gui.setScreen(create(Optional.empty())));
  }

  // For Mod Menu's Configure button. Gives back parent when settings are not allowed.
  static Screen createForModMenu(Screen parent) {
    final Minecraft minecraft = Minecraft.getInstance();
    if (registered.isEmpty() || !registered.get().access.isAllowed()) {
      sayNotAllowed(minecraft);
      return parent;
    }
    return registered.get().create(Optional.of(parent));
  }

  private void tick(Minecraft minecraft) {
    while (openKey.consumeClick()) {
      if (!access.isAllowed()) {
        sayNotAllowed(minecraft);
        continue;
      }
      minecraft.gui.setScreen(create(Optional.empty()));
    }
  }

  private SettingsScreen create(Optional<Screen> parent) {
    final var screen = new SettingsScreen(parent, config.readFile(), this::save);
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

  private void save(Config changed) {
    if (!config.change(changed)) {
      say(
          Minecraft.getInstance(),
          Component.translatable("mcbi.settings.save_failed").withStyle(ChatFormatting.RED));
    }
  }

  private static void sayNotAllowed(Minecraft minecraft) {
    say(minecraft, Component.translatable("mcbi.access.not_allowed").withStyle(ChatFormatting.RED));
  }

  private static void say(Minecraft minecraft, Component message) {
    minecraft.gui.hud.getChat().addClientSystemMessage(message);
  }
}
