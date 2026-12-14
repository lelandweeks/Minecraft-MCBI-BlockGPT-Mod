package ai.mcbi.answers;

// x and z are block coordinates: the center of the place's chunk with the most time.
public record FavoritePlace(String dimension, int x, int z, long seconds, int containerCount) {}
