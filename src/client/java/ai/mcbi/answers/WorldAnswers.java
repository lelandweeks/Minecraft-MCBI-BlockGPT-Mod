package ai.mcbi.answers;

import ai.mcbi.access.FeatureAccess;
import ai.mcbi.journal.Journal;
import ai.mcbi.journal.JournalCommand;
import ai.mcbi.journal.JournalStore;
import ai.mcbi.journal.Place;
import ai.mcbi.structures.StructureNames;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

// Every method runs on the client thread.
public final class WorldAnswers {
  // Empty when journal_enabled is false.
  private final Optional<JournalStore> store;
  private final StructureNames names;
  private final FeatureAccess access;

  public WorldAnswers(Optional<JournalStore> store, StructureNames names, FeatureAccess access) {
    this.store = store;
    this.names = names;
    this.access = access;
  }

  public void showStructures() {
    if (!canAnswerStructures()) {
      return;
    }
    final Place player = playerPlace();
    answer(journal -> StructureAnswers.listKinds(journal.structures(), names, player));
  }

  public void showDeath() {
    if (!access.isAllowed()) {
      say(notAllowed());
      return;
    }
    answer(journal -> DeathAnswer.describeLastDeath(journal.deaths(), Instant.now()));
  }

  // Structures are recorded only from the world running on this computer.
  private boolean canAnswerStructures() {
    if (!access.isAllowed()) {
      say(notAllowed());
      return false;
    }
    if (Minecraft.getInstance().getSingleplayerServer() == null) {
      say(Component.translatable("mcbi.answers.structures.single_player_only"));
      return false;
    }
    return true;
  }

  // lines runs on the journal thread, where it may read the journal.
  private void answer(Function<Journal, List<ChatText>> lines) {
    if (store.isEmpty()) {
      say(Component.translatable("mcbi.journal.off"));
      return;
    }
    final Minecraft minecraft = Minecraft.getInstance();
    store
        .get()
        .read(
            open -> {
              final List<ChatText> answered = lines.apply(open);
              minecraft.execute(() -> sayAll(answered));
            },
            closed -> minecraft.execute(() -> JournalCommand.showStatus(minecraft, closed)));
  }

  private static Place playerPlace() {
    final LocalPlayer player = Minecraft.getInstance().player;
    final BlockPos position = player.blockPosition();
    return new Place(
        player.level().dimension().identifier().toString(),
        position.getX(),
        position.getY(),
        position.getZ());
  }

  private static Component notAllowed() {
    return Component.translatable("mcbi.access.not_allowed").withStyle(ChatFormatting.RED);
  }

  private static void sayAll(List<ChatText> lines) {
    for (ChatText line : lines) {
      say(ChatComponents.toComponent(line));
    }
  }

  private static void say(Component message) {
    Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(message);
  }
}
