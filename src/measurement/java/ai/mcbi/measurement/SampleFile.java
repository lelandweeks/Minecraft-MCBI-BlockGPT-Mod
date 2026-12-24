package ai.mcbi.measurement;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

// The chunks sampled in one world.
record SampleFile(Path path) {
  static SampleFile of(Path folder, String seed) {
    return new SampleFile(folder.resolve("seed-" + seed + ".tsv.gz"));
  }

  static SampleFile ofSavedWorld(Path folder) {
    return new SampleFile(folder.resolve("saved-world.tsv.gz"));
  }

  boolean exists() {
    return Files.exists(path);
  }

  // The file gets its name once it is whole, so a run that stops early leaves none.
  void write(Consumer<Consumer<ChunkSample>> sampler) {
    final Path unfinished = path.resolveSibling(path.getFileName() + ".part");
    try {
      Files.createDirectories(path.getParent());
      try (var writer =
          new PrintWriter(
              new OutputStreamWriter(
                  new GZIPOutputStream(Files.newOutputStream(unfinished)),
                  StandardCharsets.UTF_8))) {
        sampler.accept(sample -> writer.println(sample.toLine()));
        if (writer.checkError()) {
          throw new IOException("The disk may be full");
        }
      }
      Files.move(unfinished, path);
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not write " + path, exception);
    }
  }

  void read(Consumer<ChunkSample> reader) {
    try (var lines =
        new BufferedReader(
            new InputStreamReader(
                new GZIPInputStream(Files.newInputStream(path)), StandardCharsets.UTF_8))) {
      lines.lines().map(ChunkSample::fromLine).forEach(reader);
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not read " + path, exception);
    }
  }
}
