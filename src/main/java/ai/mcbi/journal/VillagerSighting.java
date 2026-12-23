package ai.mcbi.journal;

import java.time.Instant;

// The newest line about where a villager is, a VillagerSeen or a VillagerGone.
public sealed interface VillagerSighting extends JournalEvent permits VillagerSeen, VillagerGone {
  @Override
  Instant time();

  String villagerId();
}
