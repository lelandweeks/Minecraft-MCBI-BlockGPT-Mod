package ai.mcbi.journal;

import ai.mcbi.config.ConfigState;
import ai.mcbi.port.ClientGameCalls;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class JournalCommand {
  private final JournalStore store;
  private final ConfigState config;

  public JournalCommand(JournalStore store, ConfigState config) {
    this.store = store;
    this.config = config;
  }

  // Client thread only.
  public void show() {
    final Minecraft minecraft = Minecraft.getInstance();
    if (!config.current().isJournalEnabled()) {
      ClientGameCalls.showInChat(Component.translatable("mcbi.journal.off"));
      return;
    }
    store.status(status -> minecraft.execute(() -> showStatus(minecraft, status)));
  }

  // Client thread only.
  public static void showStatus(Minecraft minecraft, JournalStatus status) {
    if (status instanceof JournalStatus.Recording recording) {
      showCounts(minecraft, recording);
    } else {
      ClientGameCalls.showInChat(describeClosed(status));
    }
  }

  // Why no world history is open.
  public static Component describeClosed(JournalStatus status) {
    return switch (status) {
      case JournalStatus.Unreadable unreadable ->
          Component.translatable("mcbi.journal.unreadable", unreadable.folder().toString())
              .withStyle(ChatFormatting.RED);
      case JournalStatus.TooNew tooNew ->
          Component.translatable("mcbi.journal.too_new", tooNew.folder().toString())
              .withStyle(ChatFormatting.RED);
      case JournalStatus.NotOpen notOpen -> Component.translatable("mcbi.journal.not_recording");
      case JournalStatus.Recording recording ->
          Component.translatable("mcbi.journal.not_recording");
    };
  }

  private static void showCounts(Minecraft minecraft, JournalStatus.Recording recording) {
    final JournalCounts counts = recording.counts();
    // On a server the journal holds only the structures the game located.
    final int structures =
        minecraft.getSingleplayerServer() == null
            ? counts.locatedStructures()
            : counts.structures();
    ClientGameCalls.showInChat(
        Component.translatable(
            "mcbi.journal.counts",
            counts.chunks(),
            counts.biomes(),
            structures,
            counts.deaths(),
            counts.portalTrips(),
            counts.containers()));
    ClientGameCalls.showInChat(
        Component.translatable("mcbi.journal.folder", recording.folder().toString())
            .withStyle(ChatFormatting.GRAY));
    if (recording.hasSaveFailed()) {
      ClientGameCalls.showInChat(
          Component.translatable("mcbi.journal.save_failed").withStyle(ChatFormatting.RED));
    }
  }
}
