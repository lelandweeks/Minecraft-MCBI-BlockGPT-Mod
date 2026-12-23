package ai.mcbi.yourworld;

import ai.mcbi.answers.ChatText;
import ai.mcbi.answers.GameNames;
import ai.mcbi.journal.ContainerContents;
import ai.mcbi.journal.SentItem;
import ai.mcbi.journal.SentItems;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// The Storage group: the player's containers and what is in them, the shulker boxes and bundles in
// them included. The ender chest is not one of them.
final class StoredItems {
  private StoredItems() {}

  static StatGroup describe(List<ContainerContents> containers) {
    final List<StatLine> lines = new ArrayList<>();
    if (!containers.isEmpty()) {
      lines.add(line("containers", containers.size()));
    }
    final Map<String, Long> countById = countItems(containers);
    if (!countById.isEmpty()) {
      lines.add(line("items", countById.values().stream().mapToLong(Long::longValue).sum()));
      countById.entrySet().stream()
          .sorted(
              Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())
                  .thenComparing(Map.Entry.comparingByKey()))
          .limit(TopKinds.SHOWN)
          .forEach(item ->
              lines.add(
                  new StatLine(GameNames.item(item.getKey()), ChatText.grouped(item.getValue()))));
    }
    return new StatGroup("mcbi.world.storage", lines);
  }

  private static Map<String, Long> countItems(List<ContainerContents> containers) {
    final Map<String, Long> countById = new HashMap<>();
    for (ContainerContents container : containers) {
      for (SentItem item : SentItems.from(container.items())) {
        countById.merge(item.id(), (long) item.count(), Long::sum);
        item.contents().forEach(held -> countById.merge(held.id(), (long) held.count(), Long::sum));
      }
    }
    return countById;
  }

  private static StatLine line(String name, long count) {
    return new StatLine(
        new ChatText.Translated("mcbi.world.storage." + name), ChatText.grouped(count));
  }
}
