package ai.mcbi.answers;

import ai.mcbi.Mcbi;
import ai.mcbi.access.FeatureAccess;
import ai.mcbi.account.AccountLink;
import ai.mcbi.ask.WorldAction;
import ai.mcbi.config.ConfigState;
import ai.mcbi.journal.Death;
import ai.mcbi.journal.Journal;
import ai.mcbi.journal.JournalCommand;
import ai.mcbi.journal.JournalRecorder;
import ai.mcbi.journal.JournalStore;
import ai.mcbi.journal.OpenJournal;
import ai.mcbi.journal.Place;
import ai.mcbi.journal.PlayedSessions;
import ai.mcbi.places.PlaceNaming;
import ai.mcbi.port.ClientGameCalls;
import ai.mcbi.portals.PlaceNames;
import ai.mcbi.portals.PortalLinks;
import ai.mcbi.portals.PortalLinksAnswer;
import ai.mcbi.portals.PortalRecords;
import ai.mcbi.settings.Settings;
import ai.mcbi.structures.StructureKind;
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
  private final JournalStore store;
  private final JournalRecorder recorder;
  private final ConfigState config;
  private final StructureNames names;
  private final FeatureAccess access;
  private final JournalCommand journalCommand;
  private final PlaceNaming placeNaming;
  private final AccountLink account;
  private final DroppedItems droppedItems;
  private final Settings settings;

  public WorldAnswers(Sources sources) {
    this.store = sources.store();
    this.recorder = sources.recorder();
    this.config = sources.config();
    this.names = sources.names();
    this.access = sources.access();
    this.journalCommand = sources.journalCommand();
    this.placeNaming = sources.placeNaming();
    this.account = sources.account();
    this.droppedItems = sources.droppedItems();
    this.settings = sources.settings();
  }

  public record Sources(
      JournalStore store,
      JournalRecorder recorder,
      ConfigState config,
      StructureNames names,
      FeatureAccess access,
      JournalCommand journalCommand,
      PlaceNaming placeNaming,
      AccountLink account,
      DroppedItems droppedItems,
      Settings settings) {}

  // The answer arrives after the request, when the player may have left the world.
  public void run(WorldAction action) {
    if (Minecraft.getInstance().player == null) {
      return;
    }
    if (isGated(action) && !access.isAllowed()) {
      say(notAllowed());
      return;
    }
    switch (action) {
      case WorldAction.NearestStructure nearest -> showNearest(nearest.structureGroup());
      case WorldAction.ListStructures list -> showStructures();
      case WorldAction.LastDeath death -> showDeath();
      case WorldAction.JournalSummary summary -> journalCommand.show();
      case WorldAction.FavoritePlaces places -> showPlaces();
      case WorldAction.LeastExplored least -> showLeastExplored();
      case WorldAction.NearestBiome nearest -> showNearestBiome(nearest.biome());
      case WorldAction.FindTrade find -> showTrades(find.wanted());
      case WorldAction.CurrentSession current -> showCurrentSession();
      case WorldAction.LastSession last -> showLastSession();
      case WorldAction.ListPortals portals -> showPortals();
      case WorldAction.OpenScreen open -> settings.openAfterChat(open.tab());
      case WorldAction.SignIn signIn -> account.signIn();
      case WorldAction.SignOut signOut -> account.signOut();
      case WorldAction.Unsupported unsupported -> say(updateTheMod());
    }
  }

  // Signing in is how a player gets access, so it never needs any. The screen asks for itself.
  private static boolean isGated(WorldAction action) {
    return !(action instanceof WorldAction.JournalSummary
        || action instanceof WorldAction.OpenScreen
        || action instanceof WorldAction.SignIn
        || action instanceof WorldAction.SignOut);
  }

  public void showStructures() {
    if (!access.isAllowed()) {
      say(notAllowed());
      return;
    }
    final Place player = playerPlace();
    final WorldType world = worldType();
    answer(open -> StructureAnswers.listKinds(structures(open.journal()), world, player));
  }

  public void showDeath() {
    if (!access.isAllowed()) {
      say(notAllowed());
      return;
    }
    droppedItems
        .latest()
        .thenAccept(dropped -> Minecraft.getInstance().execute(() -> showDeath(dropped)));
  }

  private void showDeath(Optional<DroppedAt> dropped) {
    answer(
        open -> DeathAnswer.describeLastDeath(shownDeaths(open.journal()), Instant.now(), dropped));
  }

  // On a server the recorded cause can be that of an earlier hit, so it is not shown.
  private static List<Death> shownDeaths(Journal journal) {
    if (journal.isSinglePlayer()) {
      return journal.deaths();
    }
    return journal.deaths().stream().map(Death::withoutCause).toList();
  }

  public void showPlaces() {
    if (!access.isAllowed()) {
      say(notAllowed());
      return;
    }
    final Place player = playerPlace();
    answer(placeNaming.answer(player));
  }

  private void showLeastExplored() {
    final Place player = playerPlace();
    answer(open -> ExploredDirections.describe(open.journal()::hasChunk, player));
  }

  private void showNearestBiome(String biome) {
    if (!GameIds.hasBiome(biome)) {
      say(Component.translatable("mcbi.answers.no_biome", biome));
      return;
    }
    final Place player = playerPlace();
    answer(open -> List.of(BiomeAnswer.describeNearest(open.journal().chunks(), biome, player)));
  }

  private void showTrades(WantedTrade wanted) {
    final Optional<Component> unknown = GameIds.describeUnknown(wanted);
    if (unknown.isPresent()) {
      say(unknown.get());
      return;
    }
    final Place player = playerPlace();
    answer(
        open -> TradesAnswer.describe(open.journal().villagers(), wanted, player, Instant.now()));
  }

  private void showCurrentSession() {
    final int pausedSeconds = recorder.pausedSeconds();
    answerSessions(sessions ->
        SessionAnswer.describeCurrent(
            sessions.until(Instant.now(), pausedSeconds).current(), names));
  }

  private void showLastSession() {
    answerSessions(sessions -> SessionAnswer.describeLast(sessions.last(), names, Instant.now()));
  }

  private void answerSessions(Function<PlayedSessions, List<ChatText>> lines) {
    answer(open ->
        store
            .sessions()
            .map(lines)
            .orElseGet(() -> List.of(new ChatText.Translated("mcbi.answers.session.unreadable"))));
  }

  private void showPortals() {
    final Place player = playerPlace();
    answer(open ->
        PortalLinksAnswer.describe(
            PortalLinks.from(PortalRecords.read(open)), PlaceNames.of(open.journal()), player));
  }

  private void showNearest(String groupKey) {
    final Optional<StructureKind> group = names.groupByKey(groupKey);
    if (group.isEmpty()) {
      Mcbi.LOGGER.warn(
          "BlockGPT asked for the nearest structure of group \"{}\", which this mod does not know",
          groupKey);
      say(updateTheMod());
      return;
    }
    if (!access.isAllowed()) {
      say(notAllowed());
      return;
    }
    final Place player = playerPlace();
    final WorldType world = worldType();
    answer(open ->
        List.of(
            StructureAnswers.findNearest(structures(open.journal()), group.get(), world, player)));
  }

  private List<ListedStructure> structures(Journal journal) {
    return ListedStructures.combine(journal.structures(), journal.locatedStructures(), names);
  }

  private static WorldType worldType() {
    return Minecraft.getInstance().getSingleplayerServer() == null
        ? WorldType.SERVER
        : WorldType.SINGLE_PLAYER;
  }

  // lines runs on the journal thread, where it may read the journal.
  private void answer(Function<OpenJournal, List<ChatText>> lines) {
    if (!config.current().isJournalEnabled()) {
      say(Component.translatable("mcbi.journal.off"));
      return;
    }
    final Minecraft minecraft = Minecraft.getInstance();
    store.read(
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

  private static Component updateTheMod() {
    return Component.translatable("mcbi.answers.update_mod").withStyle(ChatFormatting.RED);
  }

  private static void sayAll(List<ChatText> lines) {
    for (ChatText line : lines) {
      say(ChatComponents.toComponent(line));
    }
  }

  private static void say(Component message) {
    ClientGameCalls.showInChat(message);
  }
}
