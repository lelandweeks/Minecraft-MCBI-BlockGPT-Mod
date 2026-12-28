package ai.mcbi.portals;

import ai.mcbi.answers.ChunkCenter;
import ai.mcbi.answers.FavoritePlace;
import ai.mcbi.answers.FavoritePlaces;
import ai.mcbi.journal.ChunkPosition;
import ai.mcbi.journal.Journal;
import ai.mcbi.journal.Place;
import ai.mcbi.places.PlaceName;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// The names of the favorite places, by the positions in them. names is by busiest chunk.
public record PlaceNames(List<FavoritePlace> places, Map<ChunkPosition, PlaceName> names)
    implements PortalNames {
  public static PlaceNames of(Journal journal) {
    return new PlaceNames(
        FavoritePlaces.findFavorites(journal.chunkSeconds(), journal.playersContainers()),
        journal.placeNames());
  }

  @Override
  public Optional<String> at(Place position) {
    final var chunk =
        new ChunkPosition(
            position.dimension(),
            ChunkCenter.chunkOf(position.x()),
            ChunkCenter.chunkOf(position.z()));
    return places.stream()
        .filter(place -> place.chunks().contains(chunk))
        .findFirst()
        .flatMap(place -> Optional.ofNullable(names.get(place.busiestChunk())))
        .map(PlaceName::name);
  }
}
