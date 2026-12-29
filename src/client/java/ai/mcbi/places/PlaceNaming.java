package ai.mcbi.places;

import ai.mcbi.account.AccountClient;
import ai.mcbi.account.AccountLink;
import ai.mcbi.answers.ChatText;
import ai.mcbi.answers.FavoritePlace;
import ai.mcbi.answers.FavoritePlaces;
import ai.mcbi.answers.FavoritePlacesAnswer;
import ai.mcbi.journal.ChunkPosition;
import ai.mcbi.journal.Journal;
import ai.mcbi.journal.JournalStore;
import ai.mcbi.journal.NamedPlace;
import ai.mcbi.journal.OpenJournal;
import ai.mcbi.journal.Place;
import ai.mcbi.share.PlayerDetails;
import ai.mcbi.structures.StructureNames;
import ai.mcbi.sync.SyncStatus;
import ai.mcbi.sync.WorldHistory;
import ai.mcbi.sync.WorldSync;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;

// Lists the favorite places with the names BlockGPT suggested, and asks mcbi.ai for missing ones,
// also without the player asking for the list.
public final class PlaceNaming {
  // Chosen: places change slowly, and a look costs the journal thread little.
  private static final Duration LOOK_INTERVAL = Duration.ofMinutes(10);

  private final JournalStore store;
  private final WorldHistory history;
  private final WorldSync sync;
  private final AccountClient client;
  private final AccountLink account;
  private final StructureNames structureNames;

  // Client thread only.
  private Optional<Look> lastLook = Optional.empty();
  // Read and written on the journal thread only.
  private boolean hasSaidWhoNames;

  public PlaceNaming(Services services) {
    this.store = services.store();
    this.history = services.history();
    this.sync = services.sync();
    this.client = services.client();
    this.account = services.account();
    this.structureNames = services.structureNames();
  }

  public void register() {
    ClientPlayConnectionEvents.JOIN.register(
        (connection, sender, minecraft) -> lastLook = Optional.empty());
    ClientTickEvents.END_CLIENT_TICK.register(this::lookWhenDue);
  }

  // Only in a synced world, which already has the names other computers got.
  private void lookWhenDue(Minecraft minecraft) {
    final Optional<Path> world = sync.syncedWorld();
    if (world.isEmpty()
        || minecraft.level == null
        || history.token().isEmpty()
        || lastLook.filter(look -> look.isRecent(world.get())).isPresent()) {
      return;
    }
    lastLook = Optional.of(new Look(world.get(), System.nanoTime()));
    final DimensionTypes types = knownTypes(minecraft.level);
    store.read(
        open -> {
          if (open.folder().equals(world.get())) {
            prepareRequest(open, types);
          }
        },
        closed -> {});
  }

  private static DimensionTypes knownTypes(Level level) {
    return new DimensionTypes(
        level.dimension().identifier().toString(), PlayerDetails.dimensionType(level));
  }

  // Client thread only. The answer runs on the journal thread. With the world history off it
  // neither shows nor asks for names.
  public Function<OpenJournal, List<ChatText>> answer(Place player) {
    final Optional<String> token = history.token();
    if (token.isEmpty()) {
      return open ->
          FavoritePlacesAnswer.describePlaces(favorites(open.journal()), Map.of(), player);
    }
    final DimensionTypes types = knownTypes(Minecraft.getInstance().level);
    return open -> {
      // Runs after the list is on its way to chat.
      if (!isDeleted()) {
        store.run(() -> prepareRequest(open, types));
      }
      return describeWithNames(open, player);
    };
  }

  // Nothing more is sent about a world the player deleted from mcbi.ai.
  private boolean isDeleted() {
    return sync.status() == SyncStatus.DELETED;
  }

  private static List<FavoritePlace> favorites(Journal journal) {
    return FavoritePlaces.findFavorites(journal.chunkSeconds(), journal.playersContainers());
  }

  // Journal thread.
  private List<ChatText> describeWithNames(OpenJournal open, Place player) {
    final List<FavoritePlace> places = favorites(open.journal());
    final Map<ChunkPosition, PlaceName> names = open.journal().placeNames();
    final List<ChatText> lines =
        new ArrayList<>(FavoritePlacesAnswer.describePlaces(places, names, player));
    if (!hasSaidWhoNames && places.stream().anyMatch(place -> hasName(names, place))) {
      hasSaidWhoNames = true;
      lines.add(
          new ChatText.Note(new ChatText.Translated("mcbi.answers.favorite_places.suggested")));
    }
    return lines;
  }

  private static boolean hasName(Map<ChunkPosition, PlaceName> names, FavoritePlace place) {
    return names.containsKey(place.busiestChunk());
  }

  // Journal thread. Nothing is sent unless the time is saved first, so neither a failed request nor
  // a file that cannot be written leads to another request the same day. A place whose dimension
  // type is not known is left out.
  private void prepareRequest(OpenJournal open, DimensionTypes types) {
    final List<FavoritePlace> places =
        favorites(open.journal()).stream()
            .filter(place -> types.typeOf(place.dimension()).isPresent())
            .toList();
    final Map<ChunkPosition, PlaceName> names = open.journal().placeNames();
    final boolean hasUnnamed = places.stream().anyMatch(place -> !hasName(names, place));
    final Instant now = Instant.now();
    if (!hasUnnamed
        || !LastNamesRequest.isLongEnoughAgo(open.folder(), now)
        || !LastNamesRequest.save(open.folder(), now)) {
      return;
    }
    final List<PlaceDetails> details =
        places.stream()
            .map(place ->
                PlaceDetails.describe(
                    place,
                    types.typeOf(place.dimension()).orElseThrow(),
                    open.journal(),
                    structureNames))
            .toList();
    Minecraft.getInstance().execute(() -> send(new Unnamed(open.folder(), places, details)));
  }

  // Client thread. The world history may have been turned off since the request was prepared.
  private void send(Unnamed unnamed) {
    final Optional<String> token = history.token();
    if (token.isEmpty() || isDeleted()) {
      return;
    }
    Thread.ofVirtual()
        .name("mcbi-place-names")
        .start(
            () -> finish(unnamed, token.get(), client.namePlaces(token.get(), unnamed.details())));
  }

  // Runs on the request's thread.
  private void finish(Unnamed unnamed, String token, PlaceNamesAnswer answer) {
    switch (answer) {
      case PlaceNamesAnswer.Named named ->
          store.read(open -> keepNames(open, unnamed, named), closed -> {});
      case PlaceNamesAnswer.TokenInvalid invalid -> account.tokenRefused(token);
      case PlaceNamesAnswer.Failed failed -> {}
    }
  }

  // Journal thread. A place keeps the name it has. Names for a world the player has left are
  // dropped.
  private void keepNames(OpenJournal open, Unnamed unnamed, PlaceNamesAnswer.Named named) {
    final Map<ChunkPosition, PlaceName> held = open.journal().placeNames();
    final Instant now = Instant.now();
    for (int i = 0; i < unnamed.places().size(); i++) {
      final FavoritePlace place = unnamed.places().get(i);
      if (named.names().get(i).isPresent() && !hasName(held, place)) {
        final var name = new NamedPlace(now, place.busiestChunk(), named.names().get(i).get());
        store.recordIn(unnamed.folder(), name);
      }
    }
  }

  // When the places of a world were last looked at for ones without a name.
  private record Look(Path world, long atNanos) {
    private boolean isRecent(Path openWorld) {
      return world.equals(openWorld) && System.nanoTime() - atNanos < LOOK_INTERVAL.toNanos();
    }
  }

  // The places of one world as the journal held them when the request was prepared.
  private record Unnamed(Path folder, List<FavoritePlace> places, List<PlaceDetails> details) {}

  public record Services(
      JournalStore store,
      WorldHistory history,
      WorldSync sync,
      AccountClient client,
      AccountLink account,
      StructureNames structureNames) {}
}
