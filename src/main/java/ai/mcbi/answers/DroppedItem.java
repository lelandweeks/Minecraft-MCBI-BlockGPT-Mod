package ai.mcbi.answers;

import ai.mcbi.journal.Place;

// A stack of items on the ground as it was last seen. itemId is that of the kind of item, and
// ageTicks how long the game has counted it.
public record DroppedItem(String itemId, Place place, int ageTicks) {}
