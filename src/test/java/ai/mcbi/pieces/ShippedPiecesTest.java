package ai.mcbi.pieces;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.JarURLConnection;
import java.net.URISyntaxException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// Every piece the mod looks for, those of the game's own templates included.
class ShippedPiecesTest {
  private static final String A_TEMPLATE = "/data/minecraft/structure/igloo/top.nbt";

  private static final String OVERWORLD = "minecraft:overworld";
  private static final String END = "minecraft:the_end";

  // Chosen: all of them would take seconds.
  private static final int PIECES_TRIED = 5;

  private final BlockKinds kinds = BlockKinds.load();
  private final Map<String, PieceNeed> needs = PieceNeed.load();
  private final List<Piece> pieces = loadPieces(kinds);
  private final PieceFinder finder = new PieceFinder(kinds, pieces, needs);

  @Test
  void everyKindIsFoundFromOneOfItsPieces() {
    piecesByKind()
        .forEach((kind, ofKind) ->
            assertTrue(
                ofKind.stream().anyMatch(piece -> keysFoundAtHome(piece, 0).contains(kind)), kind));
  }

  @Test
  void noPieceIsFoundWithHalfOfItsBlocksMissing() {
    piecesByKind()
        .forEach((kind, ofKind) ->
            ofKind.stream()
                .limit(PIECES_TRIED)
                .forEach(
                    piece -> assertFalse(keysFoundAtHome(piece, 2).contains(kind), piece.name())));
  }

  @Test
  void aMonsterRoomIsNoPiece() {
    final var room = new PlacedBlocks(kinds);
    for (int x = 0; x < 9; x++) {
      for (int z = 0; z < 9; z++) {
        final boolean isWall = x == 0 || x == 8 || z == 0 || z == 8;
        for (int y = 0; y < 5; y++) {
          room.put(x, y, z, isWall ? "minecraft:cobblestone" : "minecraft:air");
        }
        room.put(x, 0, z, "minecraft:mossy_cobblestone");
      }
    }
    room.put(4, 1, 4, "minecraft:spawner");
    room.put(1, 1, 4, "minecraft:chest");
    assertEquals(Set.of(), finder.find(room, OVERWORLD));
  }

  @Test
  void anEndCityIsFoundInTheEndAndNotInTheOverworld() {
    final List<Piece> endCity = piecesByKind().get("end-city");
    assertTrue(endCity.stream().anyMatch(piece -> !finder.find(built(piece, 0), END).isEmpty()));
    endCity.forEach(piece ->
        assertFalse(keysFound(built(piece, 0), OVERWORLD).contains("end-city"), piece.name()));
  }

  // As in a world of a server's own type.
  @Test
  void nothingIsFoundInAnyOtherTypeOfDimension() {
    pieces.forEach(piece ->
        assertEquals(Set.of(), keysFound(built(piece, 0), "server:own_type"), piece.name()));
  }

  @Test
  void everyPieceHasItsNeedsAndNoBlockServersFake() {
    for (Piece piece : pieces) {
      assertTrue(needs.containsKey(piece.key()), piece.key());
      piece.blocks().forEach(block -> assertTrue(kinds.isTelling(block.id()), piece.name()));
    }
  }

  private Map<String, List<Piece>> piecesByKind() {
    return pieces.stream().collect(Collectors.groupingBy(Piece::key));
  }

  // In a type of dimension the game generates the piece in.
  private Set<String> keysFoundAtHome(Piece piece, int missingEach) {
    final String home = needs.get(piece.key()).dimensionTypes().iterator().next();
    return keysFound(built(piece, missingEach), home);
  }

  private Set<String> keysFound(PlacedBlocks world, String dimensionType) {
    return finder.find(world, dimensionType).stream()
        .map(PieceMatch::key)
        .collect(Collectors.toSet());
  }

  // Leaves out every block whose number divides by missingEach. 0 leaves out none.
  private PlacedBlocks built(Piece piece, int missingEach) {
    final var world = new PlacedBlocks(kinds);
    for (int i = 0; i < piece.blocks().size(); i++) {
      if (missingEach == 0 || i % missingEach != 0) {
        final PieceBlock block = piece.blocks().get(i);
        world.put(block.x(), block.y(), block.z(), block.id());
      }
    }
    return world;
  }

  private static List<Piece> loadPieces(BlockKinds kinds) {
    try {
      final var template =
          (JarURLConnection) PieceFinder.class.getResource(A_TEMPLATE).openConnection();
      final Path game = Path.of(template.getJarFileURL().toURI());
      try (FileSystem jar = FileSystems.newFileSystem(game)) {
        final List<Piece> pieces =
            new ArrayList<>(TemplatePieces.load(kinds, jar.getPath(TemplatePieces.TEMPLATES)));
        pieces.addAll(RecordedPieces.load(kinds));
        return pieces;
      }
    } catch (IOException | URISyntaxException exception) {
      throw new IllegalStateException("Could not open the game's jar", exception);
    }
  }
}
