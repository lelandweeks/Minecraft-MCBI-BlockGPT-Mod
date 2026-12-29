package ai.mcbi.pieces;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// Reads the pieces the game builds in code. The measurement recorded their blocks from new worlds.
public final class RecordedPieces {
  private static final String RESOURCE = "/assets/mcbi/recorded-pieces.json";

  private RecordedPieces() {}

  public static List<Piece> load(BlockKinds kinds) {
    try (InputStream stream = RecordedPieces.class.getResourceAsStream(RESOURCE);
        Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
      return new Gson()
          .fromJson(reader, PiecesFile.class).pieces().stream()
              .map(piece -> piece.toPiece(kinds))
              .toList();
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not read " + RESOURCE, exception);
    }
  }

  private record PiecesFile(List<RecordedPiece> pieces) {}

  // size is x, y and z. blocks gives the places of each block as x, y, z, x, y, z and so on.
  private record RecordedPiece(String key, String name, int[] size, Map<String, int[]> blocks) {
    Piece toPiece(BlockKinds kinds) {
      final List<PieceBlock> all = new ArrayList<>();
      blocks.forEach((id, places) -> {
        for (int i = 0; i < places.length; i += 3) {
          all.add(new PieceBlock(places[i], places[i + 1], places[i + 2], id));
        }
      });
      return new Piece(
          key, name, size[0], size[1], size[2], TellingBlocks.pick(kinds, all, size[0], size[2]));
    }
  }
}
