package ai.mcbi.journal;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class ReplacedFile {
  private static final String TEMPORARY_SUFFIX = ".tmp";

  private ReplacedFile() {}

  // Written beside path and moved over it, so a crash never leaves half a file. Does not create
  // the folder.
  public static void write(Path path, String text) throws IOException {
    final Path temporary = path.resolveSibling(path.getFileName() + TEMPORARY_SUFFIX);
    Files.writeString(temporary, text);
    Files.move(
        temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
  }
}
