package ai.mcbi.pieces;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;

// Reads the pieces the player's own game stores as templates.
public final class TemplatePieces {
  private static final String RESOURCE = "/assets/mcbi/template-pieces.json";
  static final String TEMPLATES = "data/minecraft/structure";

  private final BlockKinds kinds;
  private final PiecesFile file;

  private TemplatePieces(BlockKinds kinds, PiecesFile file) {
    this.kinds = kinds;
    this.file = file;
  }

  public static List<Piece> load(BlockKinds kinds) {
    return load(
        kinds,
        FabricLoader.getInstance()
            .getModContainer("minecraft")
            .orElseThrow()
            .findPath(TEMPLATES)
            .orElseThrow());
  }

  static List<Piece> load(BlockKinds kinds, Path folder) {
    try (InputStream stream = TemplatePieces.class.getResourceAsStream(RESOURCE);
        Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
      return new TemplatePieces(kinds, new Gson().fromJson(reader, PiecesFile.class)).read(folder);
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not read the game's structure templates", exception);
    }
  }

  private List<Piece> read(Path folder) throws IOException {
    final List<Piece> pieces = new ArrayList<>();
    try (Stream<Path> files = Files.walk(folder)) {
      for (Path path : files.filter(Files::isRegularFile).sorted().toList()) {
        final List<String> names = new ArrayList<>();
        folder.relativize(path).forEach(name -> names.add(name.toString()));
        if (file.templates().containsKey(names.getFirst())
            && names.stream().noneMatch(file.skipped()::contains)) {
          pieces.addAll(read(path, file.templates().get(names.getFirst()), names));
        }
      }
    }
    return pieces;
  }

  // One for each palette, as a shipwreck has one for each wood.
  private List<Piece> read(Path path, String key, List<String> names) throws IOException {
    final CompoundTag template;
    try (InputStream stream = Files.newInputStream(path)) {
      template = NbtIo.readCompressed(stream, NbtAccounter.unlimitedHeap());
    }
    final ListTag palettes = template.getListOrEmpty("palettes");
    if (palettes.isEmpty()) {
      return List.of(piece(key, names, template, template.getListOrEmpty("palette")));
    }
    final List<Piece> pieces = new ArrayList<>();
    for (int i = 0; i < palettes.size(); i++) {
      pieces.add(piece(key, names, template, palettes.getListOrEmpty(i)));
    }
    return pieces;
  }

  private Piece piece(String key, List<String> names, CompoundTag template, ListTag palette) {
    final List<String> ids = new ArrayList<>();
    for (int i = 0; i < palette.size(); i++) {
      final CompoundTag state = palette.getCompoundOrEmpty(i);
      // Named Name up to 26.2.
      ids.add(state.getStringOr("id", state.getStringOr("Name", "")));
    }
    final List<PieceBlock> blocks = new ArrayList<>();
    final ListTag stored = template.getListOrEmpty("blocks");
    for (int i = 0; i < stored.size(); i++) {
      final CompoundTag block = stored.getCompoundOrEmpty(i);
      final String id = ids.get(block.getIntOr("state", 0));
      if (kinds.isTelling(id)) {
        final ListTag place = block.getListOrEmpty("pos");
        blocks.add(
            new PieceBlock(place.getIntOr(0, 0), place.getIntOr(1, 0), place.getIntOr(2, 0), id));
      }
    }
    final ListTag size = template.getListOrEmpty("size");
    final int sizeX = size.getIntOr(0, 0);
    final int sizeZ = size.getIntOr(2, 0);
    return new Piece(
        key,
        String.join("/", names),
        sizeX,
        size.getIntOr(1, 0),
        sizeZ,
        TellingBlocks.pick(kinds, blocks, sizeX, sizeZ));
  }

  // templates gives the structure's key for each folder. skipped are the folders inside them, and
  // files, that hold no building.
  private record PiecesFile(Map<String, String> templates, Set<String> skipped) {}
}
