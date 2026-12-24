package ai.mcbi.measurement;

import ai.mcbi.structures.FoundStructure;
import ai.mcbi.structures.StructureNames;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

// The counts behind one table: a line for each kind of structure and guesser.
final class SectionTally {
  private final Section section;
  private final List<Guesser> guessers;
  private final StructureNames names = StructureNames.load();
  private final Map<String, Map<String, KindTally>> kinds = new TreeMap<>();
  private final Map<String, Integer> chunksWithWrong = new HashMap<>();
  private int chunks;

  SectionTally(Section section, List<Guesser> guessers) {
    this.section = section;
    this.guessers = guessers;
    for (Guesser guesser : guessers) {
      for (String kind : guesser.kinds()) {
        kinds.computeIfAbsent(kind, key -> new HashMap<>()).put(guesser.name(), new KindTally());
      }
    }
  }

  // counted holds the structures that the share of structures found is of.
  void add(String world, ChunkSample sample, Set<PlacedStructure> counted) {
    if (!section.holds().test(sample)) {
      return;
    }
    chunks++;
    final Set<String> held = kindsOf(sample.reaching());
    for (Guesser guesser : guessers) {
      final Set<String> guessed = guesser.guess(sample.contents());
      for (String kind : guesser.kinds()) {
        final KindTally tally = kinds.get(kind).get(guesser.name());
        tally.addChunk(held.contains(kind), guessed.contains(kind));
        counted.stream()
            .filter(structure -> kindOf(structure).equals(kind))
            .forEach(structure ->
                tally.addStructureChunk(world + structure.toText(), guessed.contains(kind)));
      }
      final Set<String> wrong = new HashSet<>(guessed);
      wrong.removeAll(held);
      for (String kind : wrong) {
        kinds
            .get(kind)
            .get(guesser.name())
            .addWrongGuess(held, guesser.seen(kind, sample.contents()));
      }
      if (!wrong.isEmpty()) {
        chunksWithWrong.merge(guesser.name(), 1, Integer::sum);
      }
    }
  }

  String toText() {
    final var text = new StringBuilder();
    text.append("\n## %s: %d chunks\n\n".formatted(section.title(), chunks));
    text.append("| Kind | Rules | Wrong guesses | Right, of all guesses | Own chunks found");
    text.append(
        " | Structures found | Other structures there | Blocks counted there |\n|---|---|---|---|---|---|---|---|\n");
    kinds.forEach((kind, tallies) ->
        guessers.stream()
            .map(Guesser::name)
            .filter(tallies::containsKey)
            .forEach(name ->
                text.append(
                    "| %s | %s | %s |\n".formatted(kind, name, tallies.get(name).toRow()))));
    for (Guesser guesser : guessers) {
      final int wrong = chunksWithWrong.getOrDefault(guesser.name(), 0);
      text.append(
          "\n%s: a wrong guess in %.3f of every 1,000 chunks (%d of %d)\n"
              .formatted(guesser.name(), 1000.0 * wrong / chunks, wrong, chunks));
    }
    return text.toString();
  }

  private Set<String> kindsOf(Set<PlacedStructure> structures) {
    return structures.stream().map(this::kindOf).collect(Collectors.toCollection(TreeSet::new));
  }

  private String kindOf(PlacedStructure structure) {
    return names.kindOf(new FoundStructure(structure.id(), false)).key();
  }
}
