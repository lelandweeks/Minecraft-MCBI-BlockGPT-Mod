package ai.mcbi.journal;

// What the client sees at a remembered container's place. distance is in blocks from the player's
// position to the block's center.
public record PlaceView(
    double distance, boolean hasContainer, boolean isPlaceOpaque, boolean hasOpenNeighbor) {}
