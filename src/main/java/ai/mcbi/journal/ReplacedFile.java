package ai.mcbi.journal;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileAttribute;

public final class ReplacedFile {
  private static final String TEMPORARY_SUFFIX = ".tmp";

  private ReplacedFile() {}

  // Written beside path and moved over it, so a crash never leaves half a file. Does not create
  // the folder. The file has attributes from the moment it is created.
  public static void write(Path path, String text, FileAttribute<?>... attributes)
      throws IOException {
    final Path temporary = path.resolveSibling(path.getFileName() + TEMPORARY_SUFFIX);
    // One left over from a crash would keep its own attributes.
    Files.deleteIfExists(temporary);
    Files.createFile(temporary, attributes);
    Files.writeString(temporary, text);
    Files.move(
        temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
  }
}
