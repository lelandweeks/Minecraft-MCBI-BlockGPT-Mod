package ai.mcbi.journal;

// A villager whose trades the player has opened. trades are the ones last looked at, and place is
// where it was last seen, which can be later.
public record KnownVillager(VillagerTrades trades, Place place) {}
