package ai.mcbi.answers;

import ai.mcbi.journal.KnownVillager;
import ai.mcbi.journal.Place;
import ai.mcbi.journal.TradeEnchantment;
import ai.mcbi.journal.TradeItem;
import ai.mcbi.journal.TradeOffer;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class TradesAnswer {
  private static final String ENCHANTED_BOOK = "minecraft:enchanted_book";
  private static final String BOOK = "minecraft:book";

  private TradesAnswer() {}

  public static List<ChatText> describe(
      List<KnownVillager> villagers, WantedTrade wanted, Place player, Instant now) {
    final List<Found> found = find(villagers, wanted, player);
    if (found.isEmpty()) {
      return List.of(none(wanted));
    }
    final List<ChatText> lines = new ArrayList<>();
    ShortList.first(found).forEach(trade -> lines.add(describe(trade, wanted, player, now)));
    ShortList.more(found).ifPresent(lines::add);
    return lines;
  }

  // Nearest first, then those in other dimensions, last looked at first.
  private static List<Found> find(List<KnownVillager> villagers, WantedTrade wanted, Place player) {
    final List<Found> found = new ArrayList<>();
    for (KnownVillager villager : villagers) {
      villager.trades().offers().stream()
          .filter(wanted::isMetBy)
          .forEach(offer -> found.add(new Found(villager, offer)));
    }
    found.sort(
        Comparator.comparing((Found trade) -> !trade.isIn(player.dimension()))
            .thenComparingDouble(
                trade -> trade.isIn(player.dimension()) ? trade.distance(player) : 0)
            .thenComparing(trade -> trade.villager().trades().time(), Comparator.reverseOrder()));
    return found;
  }

  private static ChatText describe(Found trade, WantedTrade wanted, Place player, Instant now) {
    final Place place = trade.villager().place();
    final List<ChatText> args = new ArrayList<>();
    args.add(subject(trade.offer(), wanted));
    args.add(GameNames.profession(trade.villager().trades().profession()));
    args.add(Position.describe(place.x(), place.y(), place.z()));
    final boolean isHere = trade.isIn(player.dimension());
    args.add(
        isHere
            ? GroundDistance.describeBlocks(trade.distance(player))
            : DimensionNames.name(place.dimension()));
    args.add(price(trade.offer(), wanted));
    args.add(TimeAgo.describe(Duration.between(trade.villager().trades().time(), now)));
    return new ChatText.Translated(
        isHere ? "mcbi.answers.trades.villager" : "mcbi.answers.trades.villager_elsewhere", args);
  }

  private static ChatText subject(TradeOffer offer, WantedTrade wanted) {
    return switch (wanted) {
      case WantedTrade.SellsEnchantment sells -> {
        final ChatText enchantment =
            offer.enchantments().stream()
                .filter(held -> held.id().equals(sells.enchantment()))
                .map(TradesAnswer::enchantment)
                .findFirst()
                .orElseThrow();
        yield offer.gives().id().equals(ENCHANTED_BOOK)
            ? enchantment
            : new ChatText.Translated(
                "mcbi.answers.trades.enchantment_on", enchantment, countOf(offer.gives()));
      }
      case WantedTrade.SellsItem sells ->
          offer.enchantments().isEmpty()
              ? countOf(offer.gives())
              : new ChatText.Translated(
                  "mcbi.answers.trades.enchanted_item",
                  countOf(offer.gives()),
                  ChatText.joined(
                      offer.enchantments().stream().map(TradesAnswer::enchantment).toList()));
      case WantedTrade.BuysItem buys -> countsOf(offer.costs());
    };
  }

  private static ChatText price(TradeOffer offer, WantedTrade wanted) {
    final ChatText price =
        wanted instanceof WantedTrade.BuysItem
            ? new ChatText.Translated("mcbi.answers.trades.pays", countOf(offer.gives()))
            : countsOf(offer.costs());
    return offer.isSoldOut()
        ? new ChatText.Translated("mcbi.answers.trades.sold_out", price)
        : price;
  }

  private static ChatText none(WantedTrade wanted) {
    return switch (wanted) {
      case WantedTrade.SellsEnchantment sells ->
          none("mcbi.answers.trades.none_sells", GameNames.enchantment(sells.enchantment()));
      case WantedTrade.SellsItem sells ->
          none("mcbi.answers.trades.none_sells", GameNames.item(sells.item()));
      case WantedTrade.BuysItem buys ->
          none("mcbi.answers.trades.none_buys", GameNames.item(buys.item()));
    };
  }

  private static ChatText none(String key, ChatText name) {
    return new ChatText.Translated(key, name, name);
  }

  private static ChatText enchantment(TradeEnchantment enchantment) {
    return new ChatText.Translated(
        "mcbi.answers.trades.enchantment",
        GameNames.enchantment(enchantment.id()),
        GameNames.enchantmentLevel(enchantment.level()));
  }

  private static ChatText countsOf(List<TradeItem> items) {
    return ChatText.joined(items.stream().map(TradesAnswer::countOf).toList());
  }

  // Emeralds and books are in nearly every price, so they read as words. The game has no plural of
  // any other item.
  private static ChatText countOf(TradeItem item) {
    return switch (item.id()) {
      case WantedTrade.EMERALD ->
          ChatText.counted(
              item.count(), "mcbi.answers.trades.emerald", "mcbi.answers.trades.emeralds");
      case BOOK ->
          ChatText.counted(item.count(), "mcbi.answers.trades.book", "mcbi.answers.trades.books");
      default ->
          item.count() == 1
              ? GameNames.item(item.id())
              : new ChatText.Translated(
                  "mcbi.answers.trades.item_count",
                  new ChatText.Plain(item.count()),
                  GameNames.item(item.id()));
    };
  }

  private record Found(KnownVillager villager, TradeOffer offer) {
    private boolean isIn(String dimension) {
      return villager.place().dimension().equals(dimension);
    }

    private double distance(Place player) {
      return GroundDistance.measureBetween(
          player.x(), player.z(), villager.place().x(), villager.place().z());
    }
  }
}
