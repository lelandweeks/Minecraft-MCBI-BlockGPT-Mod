package ai.mcbi.places;

import ai.mcbi.answers.FavoritePlace;
import ai.mcbi.journal.ChunkPosition;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// One world's place_names.json. A name belongs to the chunk its place had the most time in.
public record SavedPlaceNames(
    Optional<Instant> lastRequest, Map<ChunkPosition, PlaceName> namesByChunk) {
  public static final SavedPlaceNames NONE = new SavedPlaceNames(Optional.empty(), Map.of());

  // Chosen: places change slowly, and each request makes BlockGPT write.
  private static final Duration REQUEST_INTERVAL = Duration.ofHours(24);

  public SavedPlaceNames {
    namesByChunk = Map.copyOf(namesByChunk);
  }

  public Optional<PlaceName> nameOf(FavoritePlace place) {
    return Optional.ofNullable(namesByChunk.get(place.busiestChunk()));
  }

  public boolean hasNameAmong(List<FavoritePlace> places) {
    return places.stream().anyMatch(place -> nameOf(place).isPresent());
  }

  // token is empty while sharing is not allowed.
  public boolean isRequestDue(Optional<String> token, List<FavoritePlace> places, Instant now) {
    final boolean hasUnnamed = places.stream().anyMatch(place -> nameOf(place).isEmpty());
    final boolean isLongEnoughAgo =
        lastRequest.isEmpty()
            || Duration.between(lastRequest.get(), now).compareTo(REQUEST_INTERVAL) > 0;
    return token.isPresent() && hasUnnamed && isLongEnoughAgo;
  }

  public SavedPlaceNames withRequestAt(Instant time) {
    return new SavedPlaceNames(Optional.of(time), namesByChunk);
  }

  // names has one entry per place, in the same order. A place keeps the name it already has.
  public SavedPlaceNames withNames(List<FavoritePlace> places, List<Optional<PlaceName>> names) {
    final Map<ChunkPosition, PlaceName> merged = new HashMap<>(namesByChunk);
    for (int i = 0; i < places.size(); i++) {
      final ChunkPosition chunk = places.get(i).busiestChunk();
      names.get(i).ifPresent(name -> merged.putIfAbsent(chunk, name));
    }
    return new SavedPlaceNames(lastRequest, merged);
  }
}
