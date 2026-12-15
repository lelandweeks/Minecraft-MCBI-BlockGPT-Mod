package ai.mcbi.places;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// One world's place_names.json.
public record SavedPlaceNames(
    Optional<Instant> lastRequest, Map<PlaceKey, PlaceName> namesByPlace) {
  public static final SavedPlaceNames NONE = new SavedPlaceNames(Optional.empty(), Map.of());

  // Chosen: places change slowly, and each request makes BlockGPT write.
  private static final Duration REQUEST_INTERVAL = Duration.ofHours(24);

  public SavedPlaceNames {
    namesByPlace = Map.copyOf(namesByPlace);
  }

  public Optional<PlaceName> nameOf(PlaceKey place) {
    return Optional.ofNullable(namesByPlace.get(place));
  }

  public boolean hasNameAmong(List<PlaceKey> places) {
    return places.stream().anyMatch(place -> nameOf(place).isPresent());
  }

  // token is empty while sharing is not allowed.
  public boolean isRequestDue(Optional<String> token, List<PlaceKey> places, Instant now) {
    final boolean hasUnnamed = places.stream().anyMatch(place -> nameOf(place).isEmpty());
    final boolean isLongEnoughAgo =
        lastRequest.isEmpty()
            || Duration.between(lastRequest.get(), now).compareTo(REQUEST_INTERVAL) > 0;
    return token.isPresent() && hasUnnamed && isLongEnoughAgo;
  }

  public SavedPlaceNames withRequestAt(Instant time) {
    return new SavedPlaceNames(Optional.of(time), namesByPlace);
  }

  // names has one entry per place, in the same order. A place keeps the name it already has.
  public SavedPlaceNames withNames(List<PlaceKey> places, List<Optional<PlaceName>> names) {
    final Map<PlaceKey, PlaceName> merged = new HashMap<>(namesByPlace);
    for (int i = 0; i < places.size(); i++) {
      final PlaceKey place = places.get(i);
      names.get(i).ifPresent(name -> merged.putIfAbsent(place, name));
    }
    return new SavedPlaceNames(lastRequest, merged);
  }
}
