package ai.mcbi.structures;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.IoSupplier;

// The structures in each of the game's own tags. A server does not send its structure tags to the
// client, and the game's own data pack leaves out what other mods add to them.
final class GameStructureTags {
  private static final PackResources GAME_DATA =
      ServerPacksSource.createVanillaPackSource().fullResources();

  private GameStructureTags() {}

  // tag starts with #. Empty for a tag the game does not have, such as a data pack's.
  static Set<String> structuresIn(String tag) {
    final Identifier file =
        Identifier.parse(StructureNames.tagId(tag))
            .withPath(path -> "tags/worldgen/structure/" + path + ".json");
    final IoSupplier<InputStream> resource = GAME_DATA.getResource(PackType.SERVER_DATA, file);
    if (resource == null) {
      return Set.of();
    }
    final Set<String> structures = new HashSet<>();
    for (String value : read(file, resource).values()) {
      if (StructureNames.isTag(value)) {
        structures.addAll(structuresIn(value));
      } else {
        structures.add(value);
      }
    }
    return Set.copyOf(structures);
  }

  private static TagFile read(Identifier file, IoSupplier<InputStream> resource) {
    try (InputStream stream = resource.get()) {
      return new Gson()
          .fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), TagFile.class);
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not read " + file, exception);
    }
  }

  private record TagFile(List<String> values) {}
}
