package ai.mcbi.journal;

import java.time.Instant;
import java.util.List;

// villagerId is the villager's UUID and profession its id, such as minecraft:librarian. level is 1
// for a novice to 5 for a master.
public record VillagerTrades(
    Instant time,
    String villagerId,
    String profession,
    int level,
    Place place,
    List<TradeOffer> offers)
    implements JournalEvent {
  public VillagerTrades {
    offers = List.copyOf(offers);
  }
}
