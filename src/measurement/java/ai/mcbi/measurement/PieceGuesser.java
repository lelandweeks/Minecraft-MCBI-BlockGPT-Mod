package ai.mcbi.measurement;

import ai.mcbi.pieces.PieceMatch;
import ai.mcbi.pieces.PieceNeed;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

// Guesses from whole pieces. share gives how much of a structure's piece must match.
record PieceGuesser(String name, Map<String, PieceNeed> needs, Function<String, Double> share)
    implements Guesser {
  static PieceGuesser asShipped() {
    final Map<String, PieceNeed> needs = PieceNeed.load();
    return new PieceGuesser("pieces", needs, kind -> needs.get(kind).share());
  }

  static PieceGuesser withShare(double share) {
    return new PieceGuesser(
        "pieces %.0f%%".formatted(100 * share), PieceNeed.load(), kind -> share);
  }

  @Override
  public Set<String> kinds() {
    return needs.keySet();
  }

  @Override
  public Set<String> guess(ChunkSample chunk) {
    return chunk.matches().stream()
        .filter(this::isEnough)
        .map(PieceMatch::key)
        .collect(Collectors.toSet());
  }

  @Override
  public Set<String> seen(String kind, ChunkSample chunk) {
    return chunk.matches().stream()
        .filter(match -> match.key().equals(kind) && isEnough(match))
        .map(PieceMatch::name)
        .collect(Collectors.toSet());
  }

  private boolean isEnough(PieceMatch match) {
    return match.share() >= share.apply(match.key());
  }
}
