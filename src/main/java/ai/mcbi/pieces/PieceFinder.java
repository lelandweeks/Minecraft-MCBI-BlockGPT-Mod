package ai.mcbi.pieces;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

// Looks for pieces around a chunk. Any thread: it only reads what it was made with.
public final class PieceFinder {
  // Chosen: fewer blocks than this match by chance in a player's build.
  private static final int MIN_BLOCKS = 12;

  // Chosen: a piece seen only in part must still show this share of its blocks.
  private static final double MIN_SEEN = 0.25;

  // Chosen: a player or the terrain may have taken one anchor.
  private static final int ANCHORS = 3;

  // Chosen: most places fail within these first blocks.
  private static final int FIRST_LOOK = 10;

  private static final int CHUNK_SIZE = 16;

  // Every way the game turns and mirrors a piece, as x and z of the world for x and z of the piece.
  private static final int[][] TURNS = {
    {1, 0, 0, 1}, {0, -1, 1, 0}, {-1, 0, 0, -1}, {0, 1, -1, 0},
    {-1, 0, 0, 1}, {0, 1, 1, 0}, {1, 0, 0, -1}, {0, -1, -1, 0}
  };

  // By the dimension's type, then by the kind of the anchor's block.
  private final Map<String, Map<Integer, List<Anchor>>> anchorsByDimensionType = new HashMap<>();

  // needs has every structure the pieces are of. A piece of common blocks alone is never found, as
  // it has no anchor.
  public PieceFinder(BlockKinds kinds, List<Piece> pieces, Map<String, PieceNeed> needs) {
    for (Piece piece : pieces) {
      final PieceNeed need = needs.get(piece.key());
      if (piece.blocks().size() >= MIN_BLOCKS && countKinds(kinds, piece) >= need.kinds()) {
        add(kinds, piece, need);
      }
    }
  }

  // The pieces that touch the chunk, of the structures the game generates in its type of
  // dimension.
  public Set<PieceMatch> find(NearbyBlocks blocks, String dimensionType) {
    final Map<Integer, List<Anchor>> anchors =
        anchorsByDimensionType.getOrDefault(dimensionType, Map.of());
    final Set<PieceMatch> found = new HashSet<>();
    blocks.forEach(
        anchors::containsKey,
        (x, y, z, kind) -> {
          for (Anchor anchor : anchors.get(kind)) {
            for (int[] turn : TURNS) {
              final PieceBlock block = anchor.block();
              final var place =
                  new Place(
                      x - turn[0] * block.x() - turn[1] * block.z(),
                      y - block.y(),
                      z - turn[2] * block.x() - turn[3] * block.z(),
                      turn);
              compare(blocks, anchor.shape(), place).ifPresent(found::add);
            }
          }
        });
    return found;
  }

  private static long countKinds(BlockKinds kinds, Piece piece) {
    return piece.blocks().stream().map(block -> kinds.kindOf(block.id())).distinct().count();
  }

  private void add(BlockKinds kinds, Piece piece, PieceNeed need) {
    final int size = piece.blocks().size();
    final int[] places = new int[size * 4];
    final Map<Integer, Integer> firstOfKind = new LinkedHashMap<>();
    for (int i = 0; i < size; i++) {
      final PieceBlock block = piece.blocks().get(i);
      final int kind = kinds.add(block.id());
      places[i * 4] = block.x();
      places[i * 4 + 1] = block.y();
      places[i * 4 + 2] = block.z();
      places[i * 4 + 3] = kind;
      firstOfKind.putIfAbsent(kind, i);
    }
    final var shape = new Shape(piece, places, need);
    firstOfKind.values().stream()
        .filter(index -> !kinds.isCommon(piece.blocks().get(index).id()))
        .limit(ANCHORS)
        .forEach(index -> add(places[index * 4 + 3], new Anchor(shape, piece.blocks().get(index))));
  }

  private void add(int kind, Anchor anchor) {
    for (String dimensionType : anchor.shape().need().dimensionTypes()) {
      anchorsByDimensionType
          .computeIfAbsent(dimensionType, key -> new HashMap<>())
          .computeIfAbsent(kind, key -> new ArrayList<>())
          .add(anchor);
    }
  }

  private Optional<PieceMatch> compare(NearbyBlocks blocks, Shape shape, Place place) {
    final Piece piece = shape.piece();
    final int[] turn = place.turn();
    final int farX = place.x() + turn[0] * (piece.sizeX() - 1) + turn[1] * (piece.sizeZ() - 1);
    final int farZ = place.z() + turn[2] * (piece.sizeX() - 1) + turn[3] * (piece.sizeZ() - 1);
    final int minX = Math.min(place.x(), farX);
    final int minZ = Math.min(place.z(), farZ);
    if (!touches(minX, Math.max(place.x(), farX), blocks.chunkMinX())
        || !touches(minZ, Math.max(place.z(), farZ), blocks.chunkMinZ())) {
      return Optional.empty();
    }
    final int[] places = shape.places();
    final int size = places.length / 4;
    final double maxWrong = size * (1 - shape.need().share());
    int right = 0;
    int compared = 0;
    for (int i = 0; i < size; i++) {
      final int kind = kindAt(blocks, places, i, place);
      if (kind == BlockKinds.UNKNOWN) {
        continue;
      }
      compared++;
      if (kind == places[i * 4 + 3]) {
        right++;
      }
      if (compared - right > maxWrong || (compared == FIRST_LOOK && right * 2 < FIRST_LOOK)) {
        return Optional.empty();
      }
    }
    if (compared < Math.max(MIN_BLOCKS, size * MIN_SEEN)
        || right < compared * shape.need().share()) {
      return Optional.empty();
    }
    // Counted last, since almost every place has failed by here.
    final int kindsRight = countKindsRight(blocks, places, place);
    if (kindsRight < shape.need().kinds()) {
      return Optional.empty();
    }
    return Optional.of(
        new PieceMatch(
            piece.key(), piece.name(), minX, place.y(), minZ, right, compared, kindsRight));
  }

  private static int countKindsRight(NearbyBlocks blocks, int[] places, Place place) {
    final Set<Integer> kinds = new HashSet<>();
    for (int i = 0; i < places.length / 4; i++) {
      final int kind = kindAt(blocks, places, i, place);
      if (kind == places[i * 4 + 3]) {
        kinds.add(kind);
      }
    }
    return kinds.size();
  }

  // The kind the world has where the piece has its block of that number.
  private static int kindAt(NearbyBlocks blocks, int[] places, int block, Place place) {
    final int x = places[block * 4];
    final int z = places[block * 4 + 2];
    final int[] turn = place.turn();
    return blocks.kindAt(
        place.x() + turn[0] * x + turn[1] * z,
        place.y() + places[block * 4 + 1],
        place.z() + turn[2] * x + turn[3] * z);
  }

  private static boolean touches(int min, int max, int chunkMin) {
    return max >= chunkMin && min < chunkMin + CHUNK_SIZE;
  }

  // places holds x, y, z and the kind of each block, one after the other.
  private record Shape(Piece piece, int[] places, PieceNeed need) {}

  private record Anchor(Shape shape, PieceBlock block) {}

  // Where the piece's own corner is in the world.
  private record Place(int x, int y, int z, int[] turn) {}
}
