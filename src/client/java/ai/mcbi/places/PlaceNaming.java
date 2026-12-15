package ai.mcbi.places;

import ai.mcbi.account.AccountClient;
import ai.mcbi.account.AccountLink;
import ai.mcbi.answers.ChatText;
import ai.mcbi.answers.FavoritePlace;
import ai.mcbi.answers.FavoritePlaces;
import ai.mcbi.answers.FavoritePlacesAnswer;
import ai.mcbi.journal.Journal;
import ai.mcbi.journal.JournalStore;
import ai.mcbi.journal.OpenJournal;
import ai.mcbi.journal.Place;
import ai.mcbi.share.PlayerDetails;
import ai.mcbi.share.WorldSharing;
import ai.mcbi.structures.StructureNames;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.client.Minecraft;

// Lists the favorite places with the names BlockGPT suggested, and asks mcbi.ai for missing ones.
public final class PlaceNaming {
  private final JournalStore store;
  private final WorldSharing sharing;
  private final AccountClient client;
  private final AccountLink account;
  private final StructureNames structureNames;

  // Read and written on the journal thread only.
  private boolean hasSaidWhoNames;

  public PlaceNaming(Services services) {
    this.store = services.store();
    this.sharing = services.sharing();
    this.client = services.client();
    this.account = services.account();
    this.structureNames = services.structureNames();
  }

  // Client thread only. The answer runs on the journal thread. Without sharing it neither shows nor
  // asks for names.
  public Function<OpenJournal, List<ChatText>> answer(Place player) {
    final Optional<String> token = sharing.token();
    if (token.isEmpty()) {
      return open ->
          FavoritePlacesAnswer.describePlaces(
              favorites(open.journal()), place -> Optional.empty(), player);
    }
    final var types =
        new DimensionTypes(
            player.dimension(), PlayerDetails.dimensionType(Minecraft.getInstance().level));
    return open -> {
      // Runs after the list is on its way to chat.
      store.run(() -> prepareRequest(open, types, token));
      return describeWithNames(open, types, player);
    };
  }

  private static List<PlaceKey> keys(List<FavoritePlace> places, DimensionTypes types) {
    return places.stream().map(types::keyOf).flatMap(Optional::stream).toList();
  }

  private static List<FavoritePlace> favorites(Journal journal) {
    return FavoritePlaces.findFavorites(journal.chunkSeconds(), journal.containers());
  }

  // Journal thread.
  private List<ChatText> describeWithNames(OpenJournal open, DimensionTypes types, Place player) {
    final List<FavoritePlace> places = favorites(open.journal());
    final SavedPlaceNames saved = PlaceNamesFile.read(open.folder()).orElse(SavedPlaceNames.NONE);
    final List<ChatText> lines =
        new ArrayList<>(
            FavoritePlacesAnswer.describePlaces(
                places, place -> types.keyOf(place).flatMap(saved::nameOf), player));
    if (!hasSaidWhoNames && saved.hasNameAmong(keys(places, types))) {
      hasSaidWhoNames = true;
      lines.add(
          new ChatText.Note(new ChatText.Translated("mcbi.answers.favorite_places.suggested")));
    }
    return lines;
  }

  // Journal thread. Nothing is sent unless the time is saved first, so neither a failed request nor
  // a file that cannot be written leads to another request the same day. A place whose dimension
  // type is not known is left out.
  private void prepareRequest(OpenJournal open, DimensionTypes types, Optional<String> token) {
    final List<FavoritePlace> places =
        favorites(open.journal()).stream()
            .filter(place -> types.typeOf(place.dimension()).isPresent())
            .toList();
    final List<PlaceKey> keys = keys(places, types);
    final Instant now = Instant.now();
    final Optional<SavedPlaceNames> due =
        PlaceNamesFile.read(open.folder()).filter(saved -> saved.isRequestDue(token, keys, now));
    if (due.isEmpty() || !PlaceNamesFile.write(open.folder(), due.get().withRequestAt(now))) {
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
    Minecraft.getInstance().execute(() -> send(new Unnamed(open.folder(), keys, details)));
  }

  // Client thread. Sharing may have been turned off since the list was asked for.
  private void send(Unnamed unnamed) {
    final Optional<String> token = sharing.token();
    if (token.isEmpty()) {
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
      case PlaceNamesAnswer.Named named -> store.run(() -> keepNames(unnamed, named));
      case PlaceNamesAnswer.TokenInvalid invalid -> account.tokenRefused(token);
      case PlaceNamesAnswer.Failed failed -> {}
    }
  }

  // Journal thread.
  private static void keepNames(Unnamed unnamed, PlaceNamesAnswer.Named named) {
    PlaceNamesFile.read(unnamed.folder())
        .map(saved -> saved.withNames(unnamed.places(), named.names()))
        .ifPresent(saved -> PlaceNamesFile.write(unnamed.folder(), saved));
  }

  // The places of one world as the journal held them when the player asked for the list.
  private record Unnamed(Path folder, List<PlaceKey> places, List<PlaceDetails> details) {}

  public record Services(
      JournalStore store,
      WorldSharing sharing,
      AccountClient client,
      AccountLink account,
      StructureNames structureNames) {}
}
