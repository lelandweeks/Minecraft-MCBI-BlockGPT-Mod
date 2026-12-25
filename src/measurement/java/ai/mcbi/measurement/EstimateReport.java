package ai.mcbi.measurement;

import ai.mcbi.Mcbi;
import ai.mcbi.estimates.EstimateRules;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

// Compares the estimates for the sampled chunks with the structures in them.
final class EstimateReport {
  private static final double NANOS_PER_MS = 1_000_000.0;

  // Chosen: 10 minutes at 20 ticks a second. A chunk players spent this long near may hold builds.
  private static final int PLAYED_TICKS = 10 * 60 * 20;

  private static final int CHUNKS_PER_REGION = 32;

  private final Path path;
  private final EstimateRules rules = EstimateRules.load();
  private final List<Long> copyNanos = new ArrayList<>();
  private final List<Long> findNanos = new ArrayList<>();

  EstimateReport(Path path) {
    this.path = path;
  }

  void writeForNewWorlds(List<SampleFile> files) {
    final List<SectionTally> tallies =
        List.of(
            new SectionTally(
                new Section("Chunks chosen without looking", ChunkSample::isRandom), rules),
            new SectionTally(
                new Section(
                    "Every chunk of the structures searched for", sample -> !sample.isRandom()),
                rules));
    for (SampleFile file : files) {
      file.read(sample -> {
        addTimes(sample);
        tallies.forEach(tally -> tally.add(file.path().toString(), sample, sample.searched()));
      });
    }
    write(tallies);
  }

  // The counting rules were written from the even regions, so only the odd ones test them.
  void writeForSavedWorld(SampleFile file) {
    final List<SectionTally> tallies =
        Stream.of(
                new Section(
                    "Odd regions, played in", sample -> isOdd(sample) && isPlayedIn(sample)),
                new Section(
                    "Odd regions, the rest", sample -> isOdd(sample) && !isPlayedIn(sample)),
                new Section("Every region, played in", EstimateReport::isPlayedIn),
                new Section("Every region, the rest", sample -> !isPlayedIn(sample)))
            .map(section -> new SectionTally(section, rules))
            .toList();
    file.read(sample -> {
      addTimes(sample);
      tallies.forEach(tally -> tally.add("", sample, sample.reaching()));
    });
    write(tallies);
  }

  private static boolean isPlayedIn(ChunkSample sample) {
    return sample.inhabitedTicks() >= PLAYED_TICKS;
  }

  private static boolean isOdd(ChunkSample sample) {
    final int regionX = Math.floorDiv(sample.x(), CHUNKS_PER_REGION);
    final int regionZ = Math.floorDiv(sample.z(), CHUNKS_PER_REGION);
    return Math.floorMod(regionX + regionZ, 2) == 1;
  }

  private void write(List<SectionTally> tallies) {
    final var text = new StringBuilder("# Structure estimates, measured\n");
    tallies.forEach(tally -> text.append(tally.toText()));
    text.append("\nOn the game's thread, counting and copying blocks: ").append(times(copyNanos));
    text.append("\n\nOn another thread, looking for pieces: ")
        .append(times(findNanos))
        .append("\n");
    try {
      Files.writeString(path, text);
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not write " + path, exception);
    }
    Mcbi.LOGGER.info("Wrote {}", path);
  }

  private void addTimes(ChunkSample sample) {
    copyNanos.add(sample.copyNanos());
    findNanos.add(sample.findNanos());
  }

  private static String times(List<Long> nanos) {
    final long[] sorted = nanos.stream().mapToLong(Long::longValue).sorted().toArray();
    return "median %.3f ms, 99th percentile %.3f ms, longest %.3f ms, over %d chunks"
        .formatted(
            sorted[sorted.length / 2] / NANOS_PER_MS,
            sorted[sorted.length * 99 / 100] / NANOS_PER_MS,
            sorted[sorted.length - 1] / NANOS_PER_MS,
            sorted.length);
  }
}
