package ai.mcbi.measurement;

import ai.mcbi.estimates.EstimateRules;
import ai.mcbi.pieces.PieceNeed;
import ai.mcbi.structures.FoundStructure;
import ai.mcbi.structures.StructureNames;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

// The counts behind one table: a line for each kind of structure.
final class SectionTally {
  private final Section section;
  private final EstimateRules rules;
  private final StructureNames names = StructureNames.load();
  private final Map<String, KindTally> kinds = new TreeMap<>();
  private int chunks;
  private int chunksWithWrong;

  SectionTally(Section section, EstimateRules rules) {
    this.section = section;
    this.rules = rules;
    rules.keys().forEach(kind -> kinds.put(kind, new KindTally()));
    PieceNeed.load().keySet().forEach(kind -> kinds.put(kind, new KindTally()));
  }

  // counted holds the structures that the share of structures found is of.
  void add(String world, ChunkSample sample, Set<PlacedStructure> counted) {
    if (!section.holds().test(sample)) {
      return;
    }
    chunks++;
    final Set<String> held = kindsOf(sample.reaching());
    final Set<String> estimated = estimate(sample);
    kinds.forEach((kind, tally) -> {
      tally.addChunk(held.contains(kind), estimated.contains(kind));
      counted.stream()
          .filter(structure -> kindOf(structure).equals(kind))
          .forEach(structure ->
              tally.addStructureChunk(world + structure.toText(), estimated.contains(kind)));
    });
    final Set<String> wrong = new HashSet<>(estimated);
    wrong.removeAll(held);
    wrong.forEach(kind -> kinds.get(kind).addWrongEstimate(held, seen(kind, sample)));
    if (!wrong.isEmpty()) {
      chunksWithWrong++;
    }
  }

  String toText() {
    final var text = new StringBuilder();
    text.append("\n## %s: %d chunks\n\n".formatted(section.title(), chunks));
    text.append("| Kind | Wrong estimates | Right, of all estimates | Own chunks found");
    text.append(
        " | Structures found | Other structures there | Blocks or pieces there |\n|---|---|---|---|---|---|---|\n");
    kinds.forEach((kind, tally) ->
        text.append(
            "| %s | %s |\n".formatted(names.groupByKey(kind).orElseThrow().name(), tally.toRow())));
    text.append(
        "\nA wrong estimate in %.3f of every 1,000 chunks (%d of %d)\n"
            .formatted(1000.0 * chunksWithWrong / chunks, chunksWithWrong, chunks));
    return text.toString();
  }

  // As StructureEstimator does, from what the sample holds.
  private Set<String> estimate(ChunkSample sample) {
    final Set<String> estimated = new HashSet<>(rules.estimate(sample.contents()));
    sample.matches().forEach(match -> estimated.add(match.key()));
    return estimated;
  }

  // The blocks and pieces behind an estimate.
  private Set<String> seen(String kind, ChunkSample sample) {
    final Set<String> seen = new HashSet<>(rules.blocksSeen(kind, sample.contents()));
    sample.matches().stream()
        .filter(match -> match.key().equals(kind))
        .forEach(match -> seen.add(match.name()));
    return seen;
  }

  private Set<String> kindsOf(Set<PlacedStructure> structures) {
    return structures.stream().map(this::kindOf).collect(Collectors.toCollection(TreeSet::new));
  }

  private String kindOf(PlacedStructure structure) {
    return names.kindOf(new FoundStructure(structure.id(), false)).key();
  }
}
