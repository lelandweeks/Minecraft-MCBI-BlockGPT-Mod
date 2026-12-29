package ai.mcbi.settings;

import ai.mcbi.journal.JournalRecorder;
import ai.mcbi.journal.JournalStore;
import ai.mcbi.port.ClientGameCalls;
import java.time.Duration;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.Component;

// What the settings screen does to start a new history of a server or Realm. Client thread only.
final class NewHistoryRow {
  // Chosen: twice the game's usual 5 s, since the message runs to several lines.
  private static final Duration FAILED_TOAST_TIME = Duration.ofSeconds(10);
  private static final SystemToast.SystemToastId FAILED_TOAST =
      new SystemToast.SystemToastId(FAILED_TOAST_TIME.toMillis());

  private final JournalRecorder recorder;
  private final JournalStore store;

  NewHistoryRow(JournalRecorder recorder, JournalStore store) {
    this.recorder = recorder;
    this.store = store;
  }

  boolean isShown() {
    return Minecraft.getInstance().getSingleplayerServer() == null
        && store.openFolder().isPresent();
  }

  void press(SettingsScreen settings) {
    ClientGameCalls.setScreen(
        Optional.of(
            new ConfirmScreen(
                isConfirmed -> {
                  ClientGameCalls.setScreen(Optional.of(settings));
                  if (isConfirmed) {
                    recorder.startNewHistory(isStarted -> showResult(settings, isStarted));
                  }
                },
                Component.translatable("mcbi.settings.new_history.confirm.title"),
                Component.translatable("mcbi.settings.new_history.confirm"))));
  }

  private static void showResult(SettingsScreen settings, boolean isStarted) {
    if (!isStarted) {
      SystemToast.addOrUpdate(
          ClientGameCalls.toasts(),
          FAILED_TOAST,
          Component.translatable("mcbi.settings.title"),
          Component.translatable("mcbi.journal.save_failed"));
      return;
    }
    if (ClientGameCalls.screen().equals(Optional.of(settings))) {
      settings.reload();
    }
  }
}
