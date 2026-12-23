package ai.mcbi.yourworld;

import ai.mcbi.IdNames;
import ai.mcbi.answers.ChatText;
import ai.mcbi.answers.ChunkCenter;
import ai.mcbi.answers.DimensionNames;
import ai.mcbi.answers.FavoritePlace;
import ai.mcbi.answers.FavoritePlaces;
import ai.mcbi.answers.GameNames;
import ai.mcbi.answers.GroundDistance;
import ai.mcbi.answers.ListedStructure;
import ai.mcbi.answers.ListedStructures;
import ai.mcbi.answers.Position;
import ai.mcbi.answers.ShortDuration;
import ai.mcbi.journal.ChunkLoaded;
import ai.mcbi.journal.ChunkPosition;
import ai.mcbi.journal.ChunkSeconds;
import ai.mcbi.journal.Death;
import ai.mcbi.journal.Journal;
import ai.mcbi.journal.Place;
import ai.mcbi.journal.PlayedSession;
import ai.mcbi.journal.PlayedSessions;
import ai.mcbi.journal.WorldInfo;
import ai.mcbi.journal.WorldRecord;
import ai.mcbi.places.PlaceName;
import ai.mcbi.structures.StructureNames;
import java.time.Duration;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// Works out what the Your world tab shows from world memory.
public final class YourWorld {
  // The mod's texts are English only, so the month's name is too.
  private static final DateTimeFormatter DAY =
      DateTimeFormatter.ofPattern("d MMM uuuu", Locale.ENGLISH);

  // Set by the game.
  private static final int BLOCKS_IN_CHUNK = 16 * 16;
  private static final double BLOCKS_IN_SQUARE_KM = 1_000_000;

  // A smaller area would read as none.
  private static final double SMALLEST_AREA = 0.01;

  private static final String NETHER = "minecraft:the_nether";

  private YourWorld() {}

  // The current session of sessions ends now.
  public static WorldPage describe(
      Journal journal, PlayedSessions sessions, StructureNames names, GameFacts game) {
    return new WorldPage(
        about(journal, sessions),
        explored(journal, game.spawn()),
        time(journal),
        StoredItems.describe(journal.playersContainers()),
        found(journal, names, game.biomes()),
        deaths(journal),
        places(journal));
  }

  private static ChatText about(Journal journal, PlayedSessions sessions) {
    final ChatText world =
        new ChatText.Plain(journal.world().map(WorldRecord::world).map(WorldInfo::name).orElse(""));
    final ChatText since =
        new ChatText.Plain(DAY.format(sessions.recordingSince().atZone(ZoneId.systemDefault())));
    if (sessions.others().isEmpty()) {
      return new ChatText.Translated("mcbi.world.about.one_session", world, since);
    }
    final List<Duration> played =
        Stream.concat(sessions.others().stream(), Stream.of(sessions.current()))
            .map(PlayedSession::played)
            .toList();
    final Duration all = played.stream().reduce(Duration.ZERO, Duration::plus);
    return new ChatText.Translated(
        "mcbi.world.about.sessions",
        world,
        since,
        ChatText.grouped(played.size()),
        ShortDuration.describe(played.stream().max(Comparator.naturalOrder()).orElseThrow()),
        ShortDuration.describe(all.dividedBy(played.size())));
  }

  private static StatGroup explored(Journal journal, Optional<Place> spawn) {
    final List<StatLine> lines = new ArrayList<>();
    final Map<String, Long> chunksByDimension =
        journal.chunks().stream()
            .collect(
                Collectors.groupingBy(
                    ChunkLoaded::dimension,
                    () -> new TreeMap<>(DimensionNames.ORDER),
                    Collectors.counting()));
    chunksByDimension.forEach((dimension, count) ->
        lines.add(new StatLine(DimensionNames.label(dimension), chunks(count))));
    final OptionalDouble farthest =
        spawn.map(place -> farthest(journal, place)).orElse(OptionalDouble.empty());
    if (farthest.isPresent()) {
      lines.add(
          new StatLine(
              label("explored.farthest"),
              GroundDistance.describeGroupedBlocks(farthest.getAsDouble())));
    }
    return new StatGroup("mcbi.world.explored", lines);
  }

  private static ChatText chunks(long count) {
    final double area = Math.max(SMALLEST_AREA, count * BLOCKS_IN_CHUNK / BLOCKS_IN_SQUARE_KM);
    final ChatText areaText = new ChatText.Plain(String.format(Locale.ROOT, "%,.2f", area));
    return count == 1
        ? new ChatText.Translated("mcbi.world.explored.chunk", areaText)
        : new ChatText.Translated("mcbi.world.explored.chunks", ChatText.grouped(count), areaText);
  }

  // Empty when nothing is recorded in the dimension of the spawn.
  private static OptionalDouble farthest(Journal journal, Place spawn) {
    return journal.chunks().stream()
        .filter(chunk -> chunk.dimension().equals(spawn.dimension()))
        .mapToDouble(chunk ->
            GroundDistance.measureBetween(
                spawn.x(), spawn.z(), ChunkCenter.block(chunk.x()), ChunkCenter.block(chunk.z())))
        .max();
  }

  private static StatGroup time(Journal journal) {
    final Map<String, Long> secondsByDimension =
        journal.chunkSeconds().stream()
            .collect(
                Collectors.groupingBy(
                    spent -> spent.chunk().dimension(),
                    () -> new TreeMap<>(DimensionNames.ORDER),
                    Collectors.summingLong(ChunkSeconds::seconds)));
    final List<StatLine> lines = new ArrayList<>();
    secondsByDimension.forEach((dimension, seconds) ->
        lines.add(
            new StatLine(
                DimensionNames.label(dimension),
                ShortDuration.describe(Duration.ofSeconds(seconds)))));
    return new StatGroup("mcbi.world.time", lines);
  }

  private static StatGroup found(Journal journal, StructureNames names, Set<String> gameBiomes) {
    final List<StatLine> lines = new ArrayList<>();
    final long biomes =
        journal.chunks().stream()
            .flatMap(chunk -> chunk.biomes().stream())
            .distinct()
            .filter(gameBiomes::contains)
            .count();
    if (biomes > 0) {
      lines.add(new StatLine(label("found.biomes"), outOf(biomes, gameBiomes.size())));
    }
    final List<ListedStructure> structures =
        ListedStructures.combine(journal.structures(), journal.locatedStructures(), names);
    if (!structures.isEmpty()) {
      lines.add(new StatLine(label("found.structures"), ChatText.grouped(structures.size())));
      lines.addAll(
          TopKinds.describe(
              structures.stream()
                  .<ChatText>map(structure -> new ChatText.Plain(structure.kind().name()))
                  .toList(),
              "mcbi.world.found.more_kind",
              "mcbi.world.found.more_kinds"));
    }
    final int villagers = journal.villagers().size();
    if (villagers > 0) {
      lines.add(new StatLine(label("found.villagers"), ChatText.grouped(villagers)));
    }
    return new StatGroup("mcbi.world.found", lines);
  }

  // On a server the recorded cause can be that of an earlier hit, so it is not shown.
  private static StatGroup deaths(Journal journal) {
    final List<StatLine> lines = new ArrayList<>();
    if (journal.isSinglePlayer()) {
      lines.addAll(
          TopKinds.describe(
              journal.deaths().stream().flatMap(death -> cause(death).stream()).toList(),
              "mcbi.world.deaths.more_cause",
              "mcbi.world.deaths.more_causes"));
    }
    final long inNether =
        journal.deaths().stream().filter(death -> death.place().dimension().equals(NETHER)).count();
    if (inNether > 0) {
      lines.add(
          new StatLine(label("deaths.in_the_nether"), outOf(inNether, journal.deaths().size())));
    }
    return new StatGroup("mcbi.world.deaths", lines);
  }

  // What killed the player, or else how they died.
  private static Optional<ChatText> cause(Death death) {
    return death
        .killer()
        .map(GameNames::entity)
        .or(() -> death.cause().map(cause -> new ChatText.Plain(IdNames.toTitleWords(cause))));
  }

  private static StatGroup places(Journal journal) {
    final Map<ChunkPosition, PlaceName> names = journal.placeNames();
    final List<StatLine> lines = new ArrayList<>();
    for (FavoritePlace place :
        FavoritePlaces.findFavorites(journal.chunkSeconds(), journal.playersContainers())) {
      final ChatText name =
          Optional.ofNullable(names.get(place.busiestChunk()))
              .<ChatText>map(named -> new ChatText.Plain(named.name()))
              .orElseGet(() -> describeUnnamed(place));
      lines.add(new StatLine(name, ShortDuration.describe(Duration.ofSeconds(place.seconds()))));
    }
    return new StatGroup("mcbi.world.places", lines);
  }

  private static ChatText describeUnnamed(FavoritePlace place) {
    return new ChatText.Translated(
        "mcbi.world.places.unnamed",
        Position.describe(place.x(), place.z()),
        DimensionNames.name(place.dimension()));
  }

  private static ChatText label(String name) {
    return new ChatText.Translated("mcbi.world." + name);
  }

  private static ChatText outOf(long some, long all) {
    return new ChatText.Translated(
        "mcbi.world.out_of", ChatText.grouped(some), ChatText.grouped(all));
  }
}
