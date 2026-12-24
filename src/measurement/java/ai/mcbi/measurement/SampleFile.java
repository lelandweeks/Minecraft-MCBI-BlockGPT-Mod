package ai.mcbi.measurement;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

// The chunks sampled in one seed's world.
record SampleFile(Path path) {
  static SampleFile of(Path folder, String seed) {
    return new SampleFile(folder.resolve("seed-" + seed + ".tsv.gz"));
  }

  boolean exists() {
    return Files.exists(path);
  }

  void write(List<ChunkSample> samples) {
    try {
      Files.createDirectories(path.getParent());
      try (var writer =
          new BufferedWriter(
              new OutputStreamWriter(
                  new GZIPOutputStream(Files.newOutputStream(path)), StandardCharsets.UTF_8))) {
        for (ChunkSample sample : samples) {
          writer.write(sample.toLine());
          writer.newLine();
        }
      }
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not write " + path, exception);
    }
  }

  List<ChunkSample> read() {
    try (var reader =
        new BufferedReader(
            new InputStreamReader(
                new GZIPInputStream(Files.newInputStream(path)), StandardCharsets.UTF_8))) {
      return reader.lines().map(ChunkSample::fromLine).toList();
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not read " + path, exception);
    }
  }
}
