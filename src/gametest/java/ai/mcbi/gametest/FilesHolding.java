package ai.mcbi.gametest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;

final class FilesHolding {
  // The open world's lock. Windows lets no one else read it while the game holds it.
  private static final Path WORLD_LOCK = Path.of("session.lock");

  private FilesHolding() {}

  // Every file in folder and the folders in it whose bytes hold text, but for WORLD_LOCK.
  static List<Path> text(Path folder, String text) {
    final List<Path> holders = new ArrayList<>();
    try {
      Files.walkFileTree(
          folder,
          new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes)
                throws IOException {
              if (file.getFileName().equals(WORLD_LOCK)) {
                return FileVisitResult.CONTINUE;
              }
              try {
                // One character for each byte, so any file can be searched as text.
                if (Files.readString(file, StandardCharsets.ISO_8859_1).contains(text)) {
                  holders.add(file);
                }
              } catch (NoSuchFileException exception) {
                return visitFileFailed(file, exception);
              }
              return FileVisitResult.CONTINUE;
            }

            // The running game deletes files of its own while the folder is read.
            @Override
            public FileVisitResult visitFileFailed(Path file, IOException exception)
                throws IOException {
              if (exception instanceof NoSuchFileException) {
                return FileVisitResult.CONTINUE;
              }
              throw exception;
            }
          });
      return holders;
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not search " + folder, exception);
    }
  }
}
