package ai.mcbi.portals;

import ai.mcbi.journal.Place;
import java.time.Instant;
import java.util.Optional;

// Where the newest trip from one portal led. timesUsed and lastUsed count the trips between the two
// portals, either way.
public record PortalLink(Place from, Place to, Return back, int timesUsed, Instant lastUsed) {
  // Where the newest trip from the other side led.
  public sealed interface Return {
    record BothWays() implements Return {}

    // buildAt is where a new portal would link both ways with this one, empty when none would.
    record Elsewhere(Place arrival, Optional<Place> buildAt) implements Return {}

    record NotKnown() implements Return {}
  }
}
