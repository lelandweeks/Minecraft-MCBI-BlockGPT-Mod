package ai.mcbi.places;

// What a kept name belongs to: the chunk its place had the most time in. x and z are chunk
// coordinates.
public record PlaceKey(String dimensionType, int x, int z) {}
