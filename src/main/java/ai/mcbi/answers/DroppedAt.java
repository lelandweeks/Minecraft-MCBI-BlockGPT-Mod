package ai.mcbi.answers;

import ai.mcbi.journal.Place;

// The items dropped by the player's latest death, which was at place.
public record DroppedAt(Place place, ItemsLeft items) {}
