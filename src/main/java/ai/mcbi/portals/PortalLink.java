package ai.mcbi.portals;

import ai.mcbi.journal.Place;
import java.time.Instant;
import java.util.Optional;

// Where the newest trip from one portal led. timesUsed and lastUsed count the trips between the two
// portals, either way.
public record PortalLink(Place from, Place to, Return back, int timesUsed, Instant lastUsed) {
  // The portal on the other side, when this link uses the portal.
  public Optional<Place> across(Place portal) {
    if (from.equals(portal)) {
      return Optional.of(to);
    }
    return to.equals(portal) ? Optional.of(from) : Optional.empty();
  }

  // Where the newest trip from the other side led.
  public sealed interface Return {
    record BothWays() implements Return {}

    // advice is empty when no new portal would link both ways with this one.
    record Elsewhere(Place arrival, Optional<BuildAdvice> advice) implements Return {}

    record NotKnown() implements Return {}
  }
}
