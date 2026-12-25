package ai.mcbi.estimates;

import ai.mcbi.pieces.BlockKinds;
import ai.mcbi.pieces.NearbyChunks;
import ai.mcbi.pieces.Piece;
import ai.mcbi.pieces.PieceFinder;
import ai.mcbi.pieces.PieceMatch;
import ai.mcbi.pieces.PieceNeed;
import ai.mcbi.pieces.RecordedPieces;
import ai.mcbi.pieces.TemplatePieces;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import net.minecraft.world.level.chunk.LevelChunk;

// Estimates which structures are in a chunk from its blocks: those whose blocks are counted, and
// those with a whole piece there.
public final class StructureEstimator {
  private final EstimateRules rules = EstimateRules.load();
  private final ChunkReader reader = ChunkReader.of(rules.blocks());
  private final Map<String, PieceNeed> needs = PieceNeed.load();
  private final int[] kindByBlock;
  private final PieceFinder finder;

  private StructureEstimator(BlockKinds kinds, List<Piece> pieces) {
    this.finder = new PieceFinder(kinds, pieces, needs);
    // After the finder, which numbers the blocks of its pieces.
    this.kindByBlock = NearbyChunks.numberBlocks(kinds);
  }

  // Reads over a thousand of the game's templates, so never on the game's thread.
  public static StructureEstimator load() {
    final BlockKinds kinds = BlockKinds.load();
    final List<Piece> pieces = new ArrayList<>(TemplatePieces.load(kinds));
    pieces.addAll(RecordedPieces.load(kinds));
    return new StructureEstimator(kinds, pieces);
  }

  // The group keys of every structure it can estimate.
  public Set<String> keys() {
    final Set<String> keys = new HashSet<>(rules.keys());
    keys.addAll(needs.keySet());
    return keys;
  }

  // On the thread the chunks belong to. loaded gives the chunk that many chunks away in x and z.
  public ChunkCopy copy(
      LevelChunk chunk, BiFunction<Integer, Integer, Optional<LevelChunk>> loaded) {
    return new ChunkCopy(reader.read(chunk), NearbyChunks.copy(kindByBlock, chunk, loaded));
  }

  // The group keys of the structures estimated. Any thread.
  public Set<String> estimate(ChunkCopy copy) {
    final Set<String> keys = new HashSet<>(rules.estimate(copy.contents()));
    findPieces(copy).forEach(match -> keys.add(match.key()));
    return keys;
  }

  public Set<PieceMatch> findPieces(ChunkCopy copy) {
    return finder.find(copy.nearby(), copy.contents().dimensionType());
  }
}
