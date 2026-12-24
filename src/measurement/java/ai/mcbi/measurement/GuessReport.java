package ai.mcbi.measurement;

import ai.mcbi.Mcbi;
import ai.mcbi.guesses.GuessRules;
import ai.mcbi.guesses.RuleSet;
import ai.mcbi.structures.FoundStructure;
import ai.mcbi.structures.StructureNames;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

// Compares the guesses for the sampled chunks with the structures in them, for both rule sets.
final class GuessReport {
  private static final double NANOS_PER_MS = 1_000_000.0;

  private final Path folder;
  private final StructureNames names = StructureNames.load();
  private final GuessRules rules = GuessRules.load();
  private final Map<RuleSet, Map<String, KindTally>> tallies = new EnumMap<>(RuleSet.class);
  private final Map<RuleSet, Map<String, Integer>> chunksWithWrong = new EnumMap<>(RuleSet.class);
  private final Map<String, Integer> randomChunks = new TreeMap<>();
  private final List<Long> readNanos = new ArrayList<>();

  GuessReport(Path folder) {
    this.folder = folder;
  }

  void write(List<SampleFile> files) {
    for (RuleSet ruleSet : RuleSet.values()) {
      tallies.put(ruleSet, new TreeMap<>());
      chunksWithWrong.put(ruleSet, new TreeMap<>());
    }
    for (SampleFile file : files) {
      final List<ChunkSample> samples = file.read();
      samples.forEach(sample -> add(file.path().toString(), sample));
    }
    final Path report = folder.resolve("report.md");
    try {
      Files.writeString(report, text());
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not write " + report, exception);
    }
    Mcbi.LOGGER.info("Wrote {}", report);
  }

  private void add(String world, ChunkSample sample) {
    final Set<String> held = kinds(sample.reaching());
    readNanos.add(sample.readNanos());
    if (sample.isRandom()) {
      randomChunks.merge(sample.contents().dimension(), 1, Integer::sum);
    }
    for (RuleSet ruleSet : RuleSet.values()) {
      final Set<String> guessed = rules.guess(sample.contents(), ruleSet);
      addToTallies(ruleSet, world, sample, guessed);
      if (sample.isRandom() && !held.containsAll(guessed)) {
        chunksWithWrong.get(ruleSet).merge(sample.contents().dimension(), 1, Integer::sum);
      }
    }
  }

  private void addToTallies(
      RuleSet ruleSet, String world, ChunkSample sample, Set<String> guessed) {
    final Set<String> held = kinds(sample.reaching());
    for (String kind : rules.keys()) {
      final KindTally tally = tallies.get(ruleSet).computeIfAbsent(kind, key -> new KindTally());
      final boolean isGuessed = guessed.contains(kind);
      if (held.contains(kind)) {
        tally.addOwnChunk(sample.isRandom(), isGuessed);
      } else {
        tally.addOtherChunk(sample.isRandom());
        if (isGuessed) {
          tally.addWrongGuess(sample.isRandom(), cause(kind, sample));
        }
      }
      for (PlacedStructure structure : sample.searched()) {
        if (kind(structure).equals(kind)) {
          tally.addStructureChunk(world + structure.toText(), isGuessed);
        }
      }
    }
  }

  // What else the game knows about the chunk of a wrong guess.
  private String cause(String kind, ChunkSample sample) {
    final Set<String> held = kinds(sample.reaching());
    if (!held.isEmpty()) {
      return "holds " + String.join(", ", held);
    }
    final Set<String> near = kinds(sample.near());
    if (near.contains(kind)) {
      return "beside a piece of the same structure";
    }
    return near.isEmpty() ? "no structure" : "beside " + String.join(", ", near);
  }

  private Set<String> kinds(Set<PlacedStructure> structures) {
    return structures.stream().map(this::kind).collect(Collectors.toCollection(TreeSet::new));
  }

  private String kind(PlacedStructure structure) {
    return names.kindOf(new FoundStructure(structure.id(), false)).key();
  }

  private String text() {
    final var text = new StringBuilder();
    text.append("# Structure guesses, measured\n\n");
    text.append("Chunks chosen without looking: ").append(randomChunks).append("\n\n");
    text.append(
        "| Kind | Rule | Wrong, all chunks | Wrong, chosen without looking | Right of the guesses"
            + " made without looking | Own chunks found | Structures found | Causes |\n");
    text.append("|---|---|---|---|---|---|---|---|\n");
    for (String kind : new TreeSet<>(rules.keys())) {
      for (RuleSet ruleSet : RuleSet.values()) {
        final KindTally tally = tallies.get(ruleSet).get(kind);
        text.append("| %s | %s | %s |\n".formatted(kind, ruleSet, tally.toRow()));
      }
    }
    for (RuleSet ruleSet : RuleSet.values()) {
      text.append(
          "\n%s, wrong guess in at least one kind: %s\n".formatted(ruleSet, wrongRate(ruleSet)));
    }
    text.append("\nReading one chunk: ").append(readTimes()).append("\n");
    return text.toString();
  }

  private String wrongRate(RuleSet ruleSet) {
    final Map<String, Integer> wrong = chunksWithWrong.get(ruleSet);
    final List<String> rates = new ArrayList<>();
    rates.add(perThousand("all dimensions", sum(wrong), sum(randomChunks)));
    randomChunks.forEach((dimension, chunks) ->
        rates.add(perThousand(dimension, wrong.getOrDefault(dimension, 0), chunks)));
    return String.join("; ", rates);
  }

  private static String perThousand(String where, int wrong, int chunks) {
    return "%s %.3f per 1,000 chunks (%d of %d)"
        .formatted(where, 1000.0 * wrong / chunks, wrong, chunks);
  }

  private static int sum(Map<String, Integer> counts) {
    return counts.values().stream().mapToInt(Integer::intValue).sum();
  }

  private String readTimes() {
    final long[] sorted = readNanos.stream().mapToLong(Long::longValue).sorted().toArray();
    return "median %.3f ms, 99th percentile %.3f ms, longest %.3f ms, over %d chunks"
        .formatted(
            sorted[sorted.length / 2] / NANOS_PER_MS,
            sorted[sorted.length * 99 / 100] / NANOS_PER_MS,
            sorted[sorted.length - 1] / NANOS_PER_MS,
            sorted.length);
  }
}
