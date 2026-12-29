package ai.mcbi.pictures;

import ai.mcbi.journal.Place;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

// The portal pictures of one world, in its world history folder. A file is named by its portal's
// dimension and position, such as the_nether.13.70.-27.png, and was changed last when the picture
// was taken.
public final class PictureFolder {
  public static final String NAME = "portal-pictures";

  // Nether portals work only in these two.
  private static final Map<String, String> NAME_BY_DIMENSION =
      Map.of("minecraft:overworld", "overworld", "minecraft:the_nether", "the_nether");
  private static final Map<String, String> DIMENSION_BY_NAME =
      Map.of("overworld", "minecraft:overworld", "the_nether", "minecraft:the_nether");

  private static final String EXTENSION = "png";
  // The dimension, x, y, z and the extension.
  private static final int NAME_PARTS = 5;

  private final Path folder;

  public PictureFolder(Path worldHistoryFolder) {
    this.folder = worldHistoryFolder.resolve(NAME);
  }

  public static boolean hasPortals(String dimension) {
    return NAME_BY_DIMENSION.containsKey(dimension);
  }

  public Path fileAt(Place position) {
    return folder.resolve(
        String.join(
            ".",
            NAME_BY_DIMENSION.get(position.dimension()),
            Integer.toString(position.x()),
            Integer.toString(position.y()),
            Integer.toString(position.z()),
            EXTENSION));
  }

  // Empty before the first picture. Files the mod did not name are left out.
  public List<SavedPicture> list() throws IOException {
    if (Files.notExists(folder)) {
      return List.of();
    }
    final List<Path> files;
    try (Stream<Path> listed = Files.list(folder)) {
      files = listed.toList();
    } catch (UncheckedIOException exception) {
      throw exception.getCause();
    }
    final List<SavedPicture> pictures = new ArrayList<>();
    for (Path file : files) {
      final Optional<Place> position = position(file.getFileName().toString());
      if (position.isPresent()) {
        pictures.add(
            new SavedPicture(position.get(), Files.getLastModifiedTime(file).toInstant(), file));
      }
    }
    return pictures;
  }

  private static Optional<Place> position(String fileName) {
    final String[] parts = fileName.split("\\.", -1);
    if (parts.length != NAME_PARTS
        || !DIMENSION_BY_NAME.containsKey(parts[0])
        || !parts[4].equals(EXTENSION)) {
      return Optional.empty();
    }
    try {
      return Optional.of(
          new Place(
              DIMENSION_BY_NAME.get(parts[0]),
              Integer.parseInt(parts[1]),
              Integer.parseInt(parts[2]),
              Integer.parseInt(parts[3])));
    } catch (NumberFormatException exception) {
      return Optional.empty();
    }
  }
}
