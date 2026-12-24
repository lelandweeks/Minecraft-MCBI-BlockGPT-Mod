package ai.mcbi.measurement;

import ai.mcbi.guesses.ChunkContents;
import ai.mcbi.pieces.PieceMatch;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// One generated chunk: every block in it, and the structures the game knows there. searched holds
// the structures it was picked for, and is empty for a chunk chosen without looking. reaching has a
// piece in the chunk; near only has the chunk inside its whole box. readNanos and copyNanos are on
// the game's thread, findNanos on another.
record ChunkSample(
    int x,
    int z,
    Set<PlacedStructure> searched,
    Set<PlacedStructure> reaching,
    Set<PlacedStructure> near,
    ChunkContents contents,
    long inhabitedTicks,
    long readNanos,
    long copyNanos,
    long findNanos,
    List<PieceMatch> matches) {
  private static final String FIELD = "\t";
  private static final String ITEM = " ";
  private static final String BLOCK = "=";
  private static final String SECTION = ",";
  private static final String COUNT = ":";

  boolean isRandom() {
    return searched.isEmpty();
  }

  String toLine() {
    return String.join(
        FIELD,
        contents.dimension(),
        Integer.toString(x),
        Integer.toString(z),
        joined(searched.stream().map(PlacedStructure::toText)),
        joined(reaching.stream().map(PlacedStructure::toText)),
        joined(near.stream().map(PlacedStructure::toText)),
        joined(contents.biomes().stream()),
        joined(
            contents.blocks().entrySet().stream()
                .map(entry -> entry.getKey() + BLOCK + heightsText(entry.getValue()))),
        Long.toString(inhabitedTicks),
        Long.toString(readNanos),
        Long.toString(copyNanos),
        Long.toString(findNanos),
        joined(matches.stream().map(SampledMatches::toText)));
  }

  static ChunkSample fromLine(String line) {
    final String[] fields = line.split(FIELD, -1);
    final Map<String, Map<Integer, Integer>> blocks =
        items(fields[7])
            .map(item -> item.split(BLOCK))
            .collect(Collectors.toMap(item -> item[0], item -> heights(item[1])));
    return new ChunkSample(
        Integer.parseInt(fields[1]),
        Integer.parseInt(fields[2]),
        structures(fields[3]),
        structures(fields[4]),
        structures(fields[5]),
        new ChunkContents(fields[0], items(fields[6]).collect(Collectors.toSet()), blocks),
        Long.parseLong(fields[8]),
        Long.parseLong(fields[9]),
        Long.parseLong(fields[10]),
        Long.parseLong(fields[11]),
        items(fields[12]).map(SampledMatches::fromText).toList());
  }

  private static String heightsText(Map<Integer, Integer> heights) {
    return heights.entrySet().stream()
        .map(section -> section.getKey() + COUNT + section.getValue())
        .collect(Collectors.joining(SECTION));
  }

  private static Map<Integer, Integer> heights(String text) {
    return Stream.of(text.split(SECTION))
        .map(section -> section.split(COUNT))
        .collect(
            Collectors.toMap(
                section -> Integer.parseInt(section[0]), section -> Integer.parseInt(section[1])));
  }

  private static Set<PlacedStructure> structures(String field) {
    return items(field).map(PlacedStructure::fromText).collect(Collectors.toSet());
  }

  private static String joined(Stream<String> items) {
    return items.sorted().collect(Collectors.joining(ITEM));
  }

  private static Stream<String> items(String field) {
    return field.isEmpty() ? Stream.empty() : Stream.of(field.split(ITEM));
  }
}
