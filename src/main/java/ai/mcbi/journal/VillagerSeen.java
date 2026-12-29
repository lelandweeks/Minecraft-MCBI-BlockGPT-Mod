package ai.mcbi.journal;

import java.time.Instant;

// A villager whose trades are recorded was at place, away from where it was recorded.
public record VillagerSeen(Instant time, String villagerId, Place place)
    implements VillagerSighting {}
