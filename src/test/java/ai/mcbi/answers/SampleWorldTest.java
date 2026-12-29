package ai.mcbi.answers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ai.mcbi.journal.TradeEnchantment;
import ai.mcbi.journal.TradeItem;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

// Every answer about the sample world holds the facts expected.json gives for it.
class SampleWorldTest {
  private static final String MENDING = "minecraft:mending";

  @BeforeAll
  static void loadItems() {
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
  }

  @Test
  void theLeastAndMostExploredDirections() {
    for (SampleWorld.Case sample : SampleWorld.cases("least_explored")) {
      final var journal = sample.journal();
      final List<ChatText> answer = ExploredDirections.describe(journal::hasChunk, sample.player());
      if (sample.facts().has("nothing_recorded")) {
        assertEquals(
            List.of(new ChatText.Translated("mcbi.answers.directions.none")),
            answer,
            sample.name());
        continue;
      }
      final JsonObject least = sample.facts().getAsJsonObject("least");
      final JsonObject most = sample.facts().getAsJsonObject("most");
      assertEquals(
          List.of(
              direction("mcbi.answers.directions.least", least),
              direction("mcbi.answers.directions.most", most)),
          answer,
          sample.name());
      final List<ExploredShare> shares =
          ExploredDirections.measure(journal::hasChunk, sample.player());
      assertEquals(share(least), shares.get(share(least).direction().ordinal()), sample.name());
      assertEquals(share(most), shares.get(share(most).direction().ordinal()), sample.name());
    }
  }

  @Test
  void theNearestBiome() {
    for (SampleWorld.Case sample : SampleWorld.cases("nearest_biome")) {
      final String biome = sample.args().get("biome").getAsString();
      assertEquals(
          nearestBiome(sample, biome),
          BiomeAnswer.describeNearest(sample.journal().chunks(), biome, sample.player()),
          sample.name());
    }
  }

  @Test
  void theVillagersWithATrade() {
    for (SampleWorld.Case sample : SampleWorld.cases("find_trade")) {
      assertEquals(
          trades(sample),
          TradesAnswer.describe(
              sample.journal().villagers(), wanted(sample.args()), sample.player(), sample.now()),
          sample.name());
    }
  }

  private static ChatText direction(String key, JsonObject facts) {
    return new ChatText.Translated(
        key,
        new ChatText.Translated("mcbi.direction." + facts.get("direction").getAsString()),
        new ChatText.Plain(facts.get("seen_percent").getAsInt()));
  }

  private static ExploredShare share(JsonObject facts) {
    final Direction direction =
        Arrays.stream(Direction.values())
            .filter(named ->
                named.langKey().equals("mcbi.direction." + facts.get("direction").getAsString()))
            .findFirst()
            .orElseThrow();
    return new ExploredShare(
        direction, facts.get("chunks_seen").getAsInt(), facts.get("chunks").getAsInt());
  }

  private static ChatText nearestBiome(SampleWorld.Case sample, String biome) {
    final JsonObject facts = sample.facts();
    if (facts.has("found")) {
      final JsonObject found = facts.getAsJsonObject("found");
      return new ChatText.Translated(
          "mcbi.answers.biome.found",
          GameNames.biome(biome),
          Position.describe(found.get("x").getAsInt(), found.get("z").getAsInt()),
          blocks(found));
    }
    if (facts.has("only_in")) {
      final List<ChatText> dimensions = new ArrayList<>();
      for (JsonElement dimension : facts.getAsJsonArray("only_in")) {
        dimensions.add(DimensionNames.name(dimension.getAsString()));
      }
      return new ChatText.Translated(
          "mcbi.answers.biome.other_dimension",
          GameNames.biome(biome),
          DimensionNames.name(sample.player().dimension()),
          ChatText.joined(dimensions));
    }
    return new ChatText.Translated("mcbi.answers.biome.none", GameNames.biome(biome));
  }

  private static WantedTrade wanted(JsonObject args) {
    if (args.has("enchantment")) {
      return new WantedTrade.SellsEnchantment(args.get("enchantment").getAsString());
    }
    final String item = args.get("item").getAsString();
    return args.get("side").getAsString().equals("sells")
        ? new WantedTrade.SellsItem(item)
        : new WantedTrade.BuysItem(item);
  }

  private static List<ChatText> trades(SampleWorld.Case sample) {
    final JsonArray trades = sample.facts().getAsJsonArray("trades");
    if (trades.isEmpty()) {
      return List.of(noTrade(wanted(sample.args())));
    }
    final List<ChatText> lines = new ArrayList<>();
    for (JsonElement trade : trades) {
      lines.add(trade(trade.getAsJsonObject(), wanted(sample.args()), sample.now()));
    }
    addMore(lines, sample.facts());
    return lines;
  }

  private static ChatText noTrade(WantedTrade wanted) {
    final ChatText name =
        switch (wanted) {
          case WantedTrade.SellsEnchantment sells -> GameNames.enchantment(sells.enchantment());
          case WantedTrade.SellsItem sells -> GameNames.item(sells.item());
          case WantedTrade.BuysItem buys -> GameNames.item(buys.item());
        };
    return new ChatText.Translated(
        wanted instanceof WantedTrade.BuysItem
            ? "mcbi.answers.trades.none_buys"
            : "mcbi.answers.trades.none_sells",
        name,
        name);
  }

  private static ChatText trade(JsonObject trade, WantedTrade wanted, Instant now) {
    final var place = SampleWorld.place(trade.getAsJsonObject("place"));
    final boolean isHere = trade.has("distance");
    final ChatText gives = count(item(trade.getAsJsonObject("gives")));
    final List<ChatText> costs = new ArrayList<>();
    for (JsonElement cost : trade.getAsJsonArray("costs")) {
      costs.add(count(item(cost.getAsJsonObject())));
    }
    final boolean isBought = wanted instanceof WantedTrade.BuysItem;
    final ChatText price =
        isBought
            ? new ChatText.Translated("mcbi.answers.trades.pays", gives)
            : ChatText.joined(costs);
    return new ChatText.Translated(
        isHere ? "mcbi.answers.trades.villager" : "mcbi.answers.trades.villager_elsewhere",
        subject(trade, wanted, gives, ChatText.joined(costs)),
        GameNames.profession(trade.get("profession").getAsString()),
        Position.describe(place.x(), place.y(), place.z()),
        isHere ? blocks(trade) : DimensionNames.name(place.dimension()),
        trade.get("sold_out").getAsBoolean()
            ? new ChatText.Translated("mcbi.answers.trades.sold_out", price)
            : price,
        TimeAgo.describe(
            Duration.between(Instant.parse(trade.get("trades_seen").getAsString()), now)));
  }

  // The sample sells enchantments only on books.
  private static ChatText subject(
      JsonObject trade, WantedTrade wanted, ChatText gives, ChatText costs) {
    if (wanted instanceof WantedTrade.BuysItem) {
      return costs;
    }
    if (wanted instanceof WantedTrade.SellsItem) {
      return gives;
    }
    final JsonObject held = trade.getAsJsonArray("enchantments").get(0).getAsJsonObject();
    final var enchantment =
        new TradeEnchantment(held.get("id").getAsString(), held.get("level").getAsInt());
    assertEquals(MENDING, enchantment.id());
    return new ChatText.Translated(
        "mcbi.answers.trades.enchantment",
        GameNames.enchantment(enchantment.id()),
        GameNames.enchantmentLevel(enchantment.level()));
  }

  private static TradeItem item(JsonObject item) {
    return new TradeItem(item.get("id").getAsString(), item.get("count").getAsInt());
  }

  private static ChatText count(TradeItem item) {
    return switch (item.id()) {
      case "minecraft:emerald" ->
          ChatText.counted(
              item.count(), "mcbi.answers.trades.emerald", "mcbi.answers.trades.emeralds");
      case "minecraft:book" ->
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

  private static ChatText blocks(JsonObject facts) {
    return GroundDistance.describeBlocks(facts.get("distance").getAsInt());
  }

  private static void addMore(List<ChatText> lines, JsonObject facts) {
    final int more = facts.get("more").getAsInt();
    if (more > 0) {
      lines.add(new ChatText.Translated("mcbi.answers.more", new ChatText.Plain(more)));
    }
  }
}
