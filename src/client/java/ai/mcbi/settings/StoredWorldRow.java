package ai.mcbi.settings;

import ai.mcbi.account.AccountLink;
import ai.mcbi.port.ClientGameCalls;
import ai.mcbi.sync.SyncStatus;
import ai.mcbi.sync.WorldSync;
import java.time.Duration;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

// What the settings screen shows and does about the open world's memory on mcbi.ai. Client thread
// only.
final class StoredWorldRow {
  // Chosen: twice the game's usual 5 s, since the message runs to several lines.
  private static final Duration FAILED_TOAST_TIME = Duration.ofSeconds(10);
  private static final SystemToast.SystemToastId FAILED_TOAST =
      new SystemToast.SystemToastId(FAILED_TOAST_TIME.toMillis());

  private final WorldSync sync;
  private final AccountLink account;

  StoredWorldRow(WorldSync sync, AccountLink account) {
    this.sync = sync;
    this.account = account;
  }

  boolean isShown() {
    return sync.status() != SyncStatus.NO_WORLD;
  }

  // isHistoryOn is the switch in use, not the one changed on the screen and not saved yet.
  Component description(boolean isHistoryOn) {
    return Component.translatable("mcbi.settings.stored_world." + descriptionName(isHistoryOn));
  }

  Component buttonText() {
    return Component.translatable(
        isDeleted() ? "mcbi.settings.stored_world.resume" : "mcbi.settings.stored_world.delete");
  }

  void press(Screen settings) {
    if (isDeleted()) {
      account.token().ifPresent(sync::resumeWorld);
      return;
    }
    ClientGameCalls.setScreen(
        Optional.of(
            new ConfirmScreen(
                isConfirmed -> {
                  ClientGameCalls.setScreen(Optional.of(settings));
                  if (isConfirmed) {
                    delete();
                  }
                },
                Component.translatable("mcbi.settings.stored_world.confirm.title"),
                Component.translatable("mcbi.settings.stored_world.confirm"))));
  }

  private String descriptionName(boolean isHistoryOn) {
    if (isDeleted()) {
      return "deleted";
    }
    if (!isHistoryOn) {
      return "off";
    }
    return sync.status() == SyncStatus.SYNCED ? "synced" : "waiting";
  }

  private boolean isDeleted() {
    return sync.status() == SyncStatus.DELETED;
  }

  private void delete() {
    account.token().ifPresent(token -> sync.deleteWorld(token, StoredWorldRow::showResult));
  }

  // Runs on the sync thread. The row itself shows a world that was deleted.
  private static void showResult(boolean isDeleted) {
    if (isDeleted) {
      return;
    }
    Minecraft.getInstance()
        .execute(() ->
            SystemToast.addOrUpdate(
                ClientGameCalls.toasts(),
                FAILED_TOAST,
                Component.translatable("mcbi.settings.stored_world.failed.title"),
                Component.translatable("mcbi.settings.stored_world.failed")));
  }
}
