package ai.mcbi.structures;

/**
 * A structure the game says touches the player's chunk, by its full id. {@code hasShip} is true
 * only for an End City one of whose pieces is the ship.
 */
public record FoundStructure(String id, boolean hasShip) {}
