package ai.mcbi.pictures;

import ai.mcbi.journal.Place;
import ai.mcbi.journal.PortalTrip;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Which portals of one world a picture is due of.
public final class PictureSchedule {
  // The requirement's: at most one picture a day for each portal.
  private static final Duration SAVED_LASTS = Duration.ofDays(1);
  // Chosen: a held picture shows the portal as it was when the player walked up to it, also when
  // they had been near it for long.
  private static final Duration HELD_LASTS = Duration.ofMinutes(1);

  private final List<Dated> saved = new ArrayList<>();
  private final List<Dated> arrivals = new ArrayList<>();
  // When a picture was taken that is saved only if the player goes through the portal.
  private final Map<PortalBox, Instant> heldSince = new HashMap<>();

  public PictureSchedule(List<PortalTrip> trips, List<SavedPicture> pictures) {
    trips.forEach(trip -> arrivals.add(new Dated(trip.to(), trip.time())));
    pictures.forEach(picture -> saved.add(new Dated(picture.position(), picture.takenAt())));
  }

  // OnArrival is saved at once at position, where the player came out of the portal. OnApproach is
  // held until the player goes through, and dropped if they leave instead.
  public sealed interface Due {
    record OnArrival(Place position) implements Due {}

    record OnApproach() implements Due {}
  }

  public Optional<Due> due(PortalBox portal, Instant now) {
    final Optional<Instant> lastSaved = newest(saved, portal);
    if (isWithin(SAVED_LASTS, lastSaved, now)) {
      return Optional.empty();
    }
    final Optional<Dated> arrival =
        newestAt(arrivals, portal)
            .filter(last -> lastSaved.isEmpty() || last.time().isAfter(lastSaved.get()));
    if (arrival.isPresent()) {
      return Optional.of(new Due.OnArrival(arrival.get().place()));
    }
    return isWithin(HELD_LASTS, Optional.ofNullable(heldSince.get(portal)), now)
        ? Optional.empty()
        : Optional.of(new Due.OnApproach());
  }

  // Drops a held picture of the same portal, which would replace this one.
  public void saved(Place position, Instant takenAt) {
    heldSince.keySet().removeIf(portal -> portal.touches(position));
    saved.add(new Dated(position, takenAt));
  }

  public void held(PortalBox portal, Instant takenAt) {
    heldSince.put(portal, takenAt);
  }

  // Drops the held pictures of portals the player is no longer near, and gives those portals.
  public List<PortalBox> leave(String dimension, List<PortalBox> nearby) {
    final List<PortalBox> left =
        heldSince.keySet().stream()
            .filter(portal -> portal.dimension().equals(dimension) && !nearby.contains(portal))
            .toList();
    left.forEach(heldSince::remove);
    return left;
  }

  // The held picture of the portal the player left from is saved from here on. Gives that portal.
  public Optional<PortalBox> travelled(Place from, Place to, Instant now) {
    arrivals.add(new Dated(to, now));
    final Optional<PortalBox> entered =
        heldSince.keySet().stream()
            .filter(portal -> portal.touches(from))
            .max(Comparator.comparing(heldSince::get));
    entered.ifPresent(portal -> saved(from, heldSince.get(portal)));
    return entered;
  }

  private static boolean isWithin(Duration limit, Optional<Instant> taken, Instant now) {
    return taken.isPresent() && Duration.between(taken.get(), now).compareTo(limit) < 0;
  }

  private static Optional<Instant> newest(List<Dated> all, PortalBox portal) {
    return newestAt(all, portal).map(Dated::time);
  }

  private static Optional<Dated> newestAt(List<Dated> all, PortalBox portal) {
    return all.stream()
        .filter(dated -> portal.touches(dated.place()))
        .max(Comparator.comparing(Dated::time));
  }

  private record Dated(Place place, Instant time) {}
}
