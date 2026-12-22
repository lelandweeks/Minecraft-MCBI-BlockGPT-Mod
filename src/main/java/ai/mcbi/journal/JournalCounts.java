package ai.mcbi.journal;

public record JournalCounts(
    int chunks,
    int biomes,
    int structures,
    int locatedStructures,
    int deaths,
    int portalTrips,
    int containers) {}
