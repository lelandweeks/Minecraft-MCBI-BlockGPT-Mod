package ai.mcbi.journal;

import ai.mcbi.config.ConfigState;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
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
      minecraft
          .gui
          .hud
          .getChat()
          .addClientSystemMessage(Component.translatable("mcbi.journal.off"));
      return;
    }
    store.status(status -> minecraft.execute(() -> showStatus(minecraft, status)));
  }

  // Client thread only.
  public static void showStatus(Minecraft minecraft, JournalStatus status) {
    final ChatComponent chat = minecraft.gui.hud.getChat();
    switch (status) {
      case JournalStatus.NotOpen notOpen ->
          chat.addClientSystemMessage(Component.translatable("mcbi.journal.not_recording"));
      case JournalStatus.Recording recording -> showCounts(minecraft, chat, recording);
      case JournalStatus.Unreadable unreadable ->
          chat.addClientSystemMessage(
              Component.translatable("mcbi.journal.unreadable", unreadable.folder().toString())
                  .withStyle(ChatFormatting.RED));
      case JournalStatus.TooNew tooNew ->
          chat.addClientSystemMessage(
              Component.translatable("mcbi.journal.too_new", tooNew.folder().toString())
                  .withStyle(ChatFormatting.RED));
    }
  }

  private static void showCounts(
      Minecraft minecraft, ChatComponent chat, JournalStatus.Recording recording) {
    final JournalCounts counts = recording.counts();
    // On a server the journal holds only the structures the game located.
    final int structures =
        minecraft.getSingleplayerServer() == null
            ? counts.locatedStructures()
            : counts.structures();
    chat.addClientSystemMessage(
        Component.translatable(
            "mcbi.journal.counts",
            counts.chunks(),
            counts.biomes(),
            structures,
            counts.deaths(),
            counts.portalTrips(),
            counts.containers()));
    chat.addClientSystemMessage(
        Component.translatable("mcbi.journal.folder", recording.folder().toString())
            .withStyle(ChatFormatting.GRAY));
    if (recording.hasSaveFailed()) {
      chat.addClientSystemMessage(
          Component.translatable("mcbi.journal.save_failed").withStyle(ChatFormatting.RED));
    }
  }
}
