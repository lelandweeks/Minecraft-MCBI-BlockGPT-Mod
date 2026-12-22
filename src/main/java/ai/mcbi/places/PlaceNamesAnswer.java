package ai.mcbi.places;

import java.util.List;
import java.util.Optional;

// The answer to POST /api/mod/places/names.
public sealed interface PlaceNamesAnswer {
  // One entry per place sent, in the same order, empty where the name cannot be used.
  record Named(List<Optional<PlaceName>> names) implements PlaceNamesAnswer {
    public Named {
      names = List.copyOf(names);
    }
  }

  // mcbi.ai answered 401: the token no longer works.
  record TokenInvalid() implements PlaceNamesAnswer {}

  record Failed() implements PlaceNamesAnswer {}
}
