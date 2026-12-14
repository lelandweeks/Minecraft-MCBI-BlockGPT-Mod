package ai.mcbi.settings;

import ai.mcbi.answers.ChatText;
import ai.mcbi.journal.JournalCounts;

public final class WorldCountsLine {
  private WorldCountsLine() {}

  public static ChatText describe(JournalCounts counts) {
    return new ChatText.Translated(
        "mcbi.settings.world_counts",
        ChatText.counted(
            counts.structures(),
            "mcbi.settings.world_counts.structure",
            "mcbi.settings.world_counts.structures"),
        describeDeaths(counts),
        describePortalTrips(counts));
  }

  // On a server no structures are recorded, so none are counted.
  public static ChatText describeOnServer(JournalCounts counts) {
    return new ChatText.Translated(
        "mcbi.settings.world_counts_on_server",
        describeDeaths(counts),
        describePortalTrips(counts));
  }

  private static ChatText describeDeaths(JournalCounts counts) {
    return ChatText.counted(
        counts.deaths(), "mcbi.settings.world_counts.death", "mcbi.settings.world_counts.deaths");
  }

  private static ChatText describePortalTrips(JournalCounts counts) {
    return ChatText.counted(
        counts.portalTrips(),
        "mcbi.settings.world_counts.portal_trip",
        "mcbi.settings.world_counts.portal_trips");
  }
}
