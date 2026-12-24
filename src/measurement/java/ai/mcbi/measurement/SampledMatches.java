package ai.mcbi.measurement;

import ai.mcbi.pieces.PieceMatch;
import java.util.Collection;
import java.util.List;

// The matches of one chunk, as the sample file holds them.
final class SampledMatches {
  private static final String FIELD = ",";

  private SampledMatches() {}

  // Leaves out a match that another of its structure beats in every number the report may ask for.
  static List<PieceMatch> best(Collection<PieceMatch> matches) {
    return matches.stream()
        .filter(match -> matches.stream().noneMatch(other -> beats(other, match)))
        .toList();
  }

  static String toText(PieceMatch match) {
    return String.join(
        FIELD,
        match.key(),
        match.name(),
        Integer.toString(match.x()),
        Integer.toString(match.y()),
        Integer.toString(match.z()),
        Integer.toString(match.right()),
        Integer.toString(match.compared()),
        Integer.toString(match.kindsRight()));
  }

  static PieceMatch fromText(String text) {
    final String[] fields = text.split(FIELD);
    final int[] numbers = new int[fields.length];
    for (int i = 2; i < fields.length; i++) {
      numbers[i] = Integer.parseInt(fields[i]);
    }
    return new PieceMatch(
        fields[0],
        fields[1],
        numbers[2],
        numbers[3],
        numbers[4],
        numbers[5],
        numbers[6],
        numbers[7]);
  }

  private static boolean beats(PieceMatch other, PieceMatch match) {
    return other.key().equals(match.key())
        && !other.equals(match)
        && other.right() >= match.right()
        && other.kindsRight() >= match.kindsRight()
        && other.share() >= match.share()
        && (other.right() > match.right()
            || other.share() > match.share()
            || other.kindsRight() > match.kindsRight()
            || other.toString().compareTo(match.toString()) < 0);
  }
}
