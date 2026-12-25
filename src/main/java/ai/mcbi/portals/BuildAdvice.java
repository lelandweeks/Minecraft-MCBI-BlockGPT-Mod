package ai.mcbi.portals;

import ai.mcbi.answers.ChatText;
import ai.mcbi.answers.DimensionNames;
import ai.mcbi.journal.Place;
import java.util.Optional;

// A new portal at buildAt would link both ways with a portal that comes back elsewhere. alsoMoves
// is another known portal that the game would then lead to the new one too.
public record BuildAdvice(Place buildAt, Optional<Place> alsoMoves) {
  ChatText describe(PortalNames names) {
    final ChatText position = PortalNames.position(buildAt);
    return alsoMoves
        .<ChatText>map(moved ->
            new ChatText.Translated(
                "mcbi.answers.portals.also_moves", position, names.describe(moved)))
        .orElseGet(() ->
            new ChatText.Translated(
                "mcbi.answers.portals.build", DimensionNames.name(buildAt.dimension()), position));
  }
}
