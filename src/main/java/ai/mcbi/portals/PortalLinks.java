package ai.mcbi.portals;

import ai.mcbi.journal.Place;
import ai.mcbi.journal.PortalStar;
import ai.mcbi.journal.PortalTrip;
import ai.mcbi.pictures.SavedPicture;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

// Works out the portals and their links from the recorded trips between the Overworld and the
// Nether, and finds the portals that only have a picture.
public final class PortalLinks {
  // Chosen: a player stands anywhere in a portal, usually two blocks wide, so its trips start and
  // end a block or two apart.
  private static final int SAME_PORTAL_DISTANCE = 3;

  private static final Set<String> LINKED_DIMENSIONS =
      Set.of(PortalRules.OVERWORLD, PortalRules.NETHER);

  // Oldest first, with both ends moved to their portal's position.
  private final List<PortalTrip> trips;
  // The newest trip from each portal, by the portal's position.
  private final Map<Place, PortalTrip> newestFrom = new LinkedHashMap<>();
  private final Set<Place> portals;
  private final Set<Place> starred;
  private final Map<Place, Place> portalByPosition;

  private PortalLinks(
      List<PortalTrip> trips, Set<Place> starred, Map<Place, Place> portalByPosition) {
    this.trips = List.copyOf(trips);
    this.starred = Set.copyOf(starred);
    this.portalByPosition = Map.copyOf(portalByPosition);
    this.portals = Set.copyOf(portalByPosition.values());
    trips.forEach(trip -> newestFrom.put(trip.from(), trip));
  }

  public static PortalLinks from(PortalRecords records) {
    final List<PortalTrip> trips =
        records.trips().stream()
            .filter(trip ->
                Set.copyOf(List.of(trip.from().dimension(), trip.to().dimension()))
                    .equals(LINKED_DIMENSIONS))
            .sorted(Comparator.comparing(PortalTrip::time))
            .toList();
    final Map<Place, Place> portalByPosition = groupPositions(trips, records);
    final List<PortalTrip> moved =
        trips.stream()
            .map(trip ->
                new PortalTrip(
                    trip.time(),
                    portalByPosition.get(trip.from()),
                    portalByPosition.get(trip.to())))
            .toList();
    return new PortalLinks(
        moved,
        findStarred(records.stars(), Set.copyOf(portalByPosition.values())),
        portalByPosition);
  }

  public boolean isEmpty() {
    return trips.isEmpty();
  }

  // The portal at a position of a trip or a picture.
  public Optional<Place> portalAt(Place position) {
    return Optional.ofNullable(portalByPosition.get(position));
  }

  // One link for each portal a trip started from, and one for the two portals of a link that goes
  // both ways.
  public List<PortalLink> pairs() {
    return newestFrom.values().stream()
        .map(this::link)
        .filter(link ->
            !(link.back() instanceof PortalLink.Return.BothWays)
                || !PortalRules.isNether(link.from()))
        .toList();
  }

  // The portals with a picture and no trip.
  public List<Place> unused() {
    return portals.stream()
        .filter(portal -> trips.stream().noneMatch(trip -> touches(trip, portal)))
        .sorted(Comparator.comparing(Place::toString))
        .toList();
  }

  // Of the portals the link stands for, the starred ones: the one it starts from, and the other
  // one unless that has a link of its own.
  public List<Place> stars(PortalLink link) {
    final boolean hasOwnLink =
        !(link.back() instanceof PortalLink.Return.BothWays) && newestFrom.containsKey(link.to());
    final List<Place> own = hasOwnLink ? List.of(link.from()) : List.of(link.from(), link.to());
    return own.stream().filter(starred::contains).toList();
  }

  public List<Place> stars(Place portal) {
    return starred.contains(portal) ? List.of(portal) : List.of();
  }

  // The newest line of a portal says whether it is starred, and of two with the same time, the
  // later one in the log. A star with no portal near it shows nowhere.
  private static Set<Place> findStarred(List<PortalStar> stars, Set<Place> portals) {
    final Map<Place, PortalStar> newest = new HashMap<>();
    for (PortalStar star : stars) {
      nearestPortal(star.place(), portals)
          .ifPresent(portal -> newest.merge(portal, star, PortalLinks::newer));
    }
    return newest.entrySet().stream()
        .filter(entry -> entry.getValue().isStarred())
        .map(Map.Entry::getKey)
        .collect(Collectors.toSet());
  }

  // A portal's place can shift a block or two as it is used.
  private static Optional<Place> nearestPortal(Place star, Set<Place> portals) {
    return portals.stream()
        .filter(portal -> isSamePortal(portal, star))
        .min(
            Comparator.comparingLong((Place portal) -> PortalRules.distanceSquared(portal, star))
                .thenComparing(Place::toString));
  }

  private static PortalStar newer(PortalStar earlierInLog, PortalStar laterInLog) {
    return laterInLog.time().isBefore(earlierInLog.time()) ? earlierInLog : laterInLog;
  }

  private static boolean touches(PortalTrip trip, Place portal) {
    return trip.from().equals(portal) || trip.to().equals(portal);
  }

  // The link of each portal in the dimension. A portal the player only arrived at has the link of
  // the newest trip into it.
  public List<PortalLink> touching(String dimension) {
    final List<PortalLink> links = new ArrayList<>();
    for (Place portal : portals) {
      if (!portal.dimension().equals(dimension)) {
        continue;
      }
      if (newestFrom.containsKey(portal)) {
        links.add(link(newestFrom.get(portal)));
        continue;
      }
      final PortalTrip arrival = newestTo(portal);
      // Otherwise the portal it came from leads elsewhere by now, as after a rebuild.
      if (newestFrom.get(arrival.from()).to().equals(portal)) {
        links.add(link(arrival));
      }
    }
    return links;
  }

  private PortalTrip newestTo(Place portal) {
    return trips.reversed().stream()
        .filter(trip -> trip.to().equals(portal))
        .findFirst()
        .orElseThrow();
  }

  private PortalLink link(PortalTrip trip) {
    int timesUsed = 0;
    Instant lastUsed = trip.time();
    for (PortalTrip other : trips) {
      if (isBetween(other, trip.from(), trip.to())) {
        timesUsed++;
        lastUsed = other.time();
      }
    }
    return new PortalLink(trip.from(), trip.to(), back(trip), timesUsed, lastUsed);
  }

  private static boolean isBetween(PortalTrip trip, Place one, Place other) {
    return (trip.from().equals(one) && trip.to().equals(other))
        || (trip.from().equals(other) && trip.to().equals(one));
  }

  private PortalLink.Return back(PortalTrip trip) {
    final PortalTrip back = newestFrom.get(trip.to());
    if (back == null) {
      return new PortalLink.Return.NotKnown();
    }
    return back.to().equals(trip.from())
        ? new PortalLink.Return.BothWays()
        : new PortalLink.Return.Elsewhere(back.to(), advise(trip.from()));
  }

  // Empty when the game would not link a portal there both ways with this one, or one stands there.
  private Optional<BuildAdvice> advise(Place portal) {
    final Place target = PortalRules.otherSide(portal);
    final Place built = PortalRules.withinHeights(target);
    final List<Place> withBuilt = new ArrayList<>(portals);
    withBuilt.add(built);
    final boolean leadsThere = PortalRules.closest(target, withBuilt).equals(Optional.of(built));
    final boolean leadsBack =
        PortalRules.closest(PortalRules.otherSide(built), portals).equals(Optional.of(portal));
    final boolean isFree = portals.stream().noneMatch(other -> isSamePortal(other, built));
    return leadsThere && leadsBack && isFree
        ? Optional.of(new BuildAdvice(built, findMoved(portal, built)))
        : Optional.empty();
  }

  // Another portal that leads to a known one now and would lead to the built one. The nearest to
  // the portal the advice is for.
  private Optional<Place> findMoved(Place portal, Place built) {
    return portals.stream()
        .filter(other -> !other.equals(portal) && other.dimension().equals(portal.dimension()))
        .filter(other -> isMovedBy(built, PortalRules.otherSide(other)))
        .min(
            Comparator.comparingLong((Place other) -> PortalRules.distanceSquared(other, portal))
                .thenComparing(Place::toString));
  }

  private boolean isMovedBy(Place built, Place target) {
    final List<Place> withBuilt = new ArrayList<>(portals);
    withBuilt.add(built);
    return PortalRules.closest(target, portals).isPresent()
        && PortalRules.closest(target, withBuilt).equals(Optional.of(built));
  }

  // The portal each position belongs to, named by the position of its newest trip, or of its
  // picture when it has none. trips are oldest first. Positions a few blocks apart join groups, so
  // a wide portal is one.
  private static Map<Place, Place> groupPositions(List<PortalTrip> trips, PortalRecords records) {
    final Map<Place, List<Place>> groupByPosition = new HashMap<>();
    for (PortalTrip trip : trips) {
      join(groupByPosition, trip.from());
      join(groupByPosition, trip.to());
    }
    records.pictures().forEach(picture -> join(groupByPosition, picture.position()));
    final Map<Place, Place> portalByPosition = new HashMap<>();
    for (SavedPicture picture : records.pictures()) {
      name(portalByPosition, groupByPosition.get(picture.position()), picture.position());
    }
    for (PortalTrip trip : trips) {
      name(portalByPosition, groupByPosition.get(trip.from()), trip.from());
      name(portalByPosition, groupByPosition.get(trip.to()), trip.to());
    }
    return portalByPosition;
  }

  private static void join(Map<Place, List<Place>> groupByPosition, Place position) {
    if (groupByPosition.containsKey(position)) {
      return;
    }
    final List<Place> group = new ArrayList<>(List.of(position));
    for (List<Place> near : groupsNear(groupByPosition, position)) {
      group.addAll(near);
    }
    group.forEach(member -> groupByPosition.put(member, group));
  }

  private static Collection<List<Place>> groupsNear(
      Map<Place, List<Place>> groupByPosition, Place position) {
    // By the group's first member, since a group can be near in several of its positions.
    final Map<Place, List<Place>> near = new LinkedHashMap<>();
    groupByPosition.forEach((other, group) -> {
      if (isSamePortal(other, position)) {
        near.put(group.getFirst(), group);
      }
    });
    return near.values();
  }

  private static boolean isSamePortal(Place one, Place other) {
    return one.dimension().equals(other.dimension())
        && PortalRules.distanceSquared(one, other) <= SAME_PORTAL_DISTANCE * SAME_PORTAL_DISTANCE;
  }

  private static void name(Map<Place, Place> portalByPosition, List<Place> group, Place portal) {
    group.forEach(member -> portalByPosition.put(member, portal));
  }
}
