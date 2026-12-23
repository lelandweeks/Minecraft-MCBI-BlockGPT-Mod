package ai.mcbi.journal;

import java.time.Instant;

// Where a villager with recorded trades was last seen. isGone is whether it was not there since,
// and time is that of the line that says so.
public record LastPlace(Place place, boolean isGone, Instant time) {}
