package ai.mcbi.pictures;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ai.mcbi.journal.Place;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PictureFolderTest {
  private static final Instant TAKEN_AT = Instant.parse("2026-12-13T10:15:30Z");

  @TempDir private Path worldFolder;

  @Test
  void listsOnlyThePicturesTheModNamed() throws IOException {
    final var folder = new PictureFolder(worldFolder);
    assertEquals(List.of(), folder.list());

    final var position = new Place("minecraft:the_nether", 13, 70, -27);
    final Path file = folder.fileAt(position);
    Files.createDirectories(file.getParent());
    Files.writeString(file, "picture");
    Files.setLastModifiedTime(file, FileTime.from(TAKEN_AT));
    for (String other :
        List.of(
            "notes.txt", "the_end.1.2.3.png", "overworld.1.2.x.png", "overworld.1.2.3.png.tmp")) {
      Files.writeString(file.resolveSibling(other), "");
    }

    assertEquals(List.of(new SavedPicture(position, TAKEN_AT, file)), folder.list());
  }
}
