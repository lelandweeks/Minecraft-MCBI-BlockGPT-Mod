package ai.mcbi.journal;

import java.time.Instant;

// A villager whose trades are recorded died, or was not at its last place.
public record VillagerGone(Instant time, String villagerId) implements VillagerSighting {}
