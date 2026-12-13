package ai.mcbi.journal;

import com.mojang.brigadier.Command;
import java.util.Optional;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;

public final class JournalCommand {
  // Empty when journal_enabled is false.
  private final Optional<JournalStore> store;

  public JournalCommand(Optional<JournalStore> store) {
    this.store = store;
  }

  public int show(FabricClientCommandSource source) {
    if (store.isEmpty()) {
      source.sendFeedback(Component.translatable("mcbi.journal.off"));
      return Command.SINGLE_SUCCESS;
    }
    final Minecraft minecraft = Minecraft.getInstance();
    store.get().status(status -> minecraft.execute(() -> showStatus(minecraft, status)));
    return Command.SINGLE_SUCCESS;
  }

  private static void showStatus(Minecraft minecraft, JournalStatus status) {
    final ChatComponent chat = minecraft.gui.hud.getChat();
    switch (status) {
      case JournalStatus.NotOpen notOpen ->
          chat.addClientSystemMessage(Component.translatable("mcbi.journal.not_recording"));
      case JournalStatus.Recording recording -> showCounts(chat, recording);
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

  private static void showCounts(ChatComponent chat, JournalStatus.Recording recording) {
    final JournalCounts counts = recording.counts();
    chat.addClientSystemMessage(
        Component.translatable(
            "mcbi.journal.counts",
            counts.chunks(),
            counts.biomes(),
            counts.structures(),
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
