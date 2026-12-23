package ai.mcbi.portals;

import ai.mcbi.answers.ChatText;
import ai.mcbi.journal.Place;
import java.util.Optional;

// One link of the Portals tab. details is the text under it, and advice how to give it a link of
// its own.
public record PortalRow(
    Place overworld, Place nether, Way way, ChatText details, Optional<ChatText> advice) {
  // How the two portals link. An arrow points the way the player travelled.
  public enum Way {
    BOTH_WAYS("mcbi.portals.arrow.both", "mcbi.portals.both_ways"),
    ONE_WAY_TO_NETHER("mcbi.portals.arrow.to_nether", "mcbi.portals.one_way"),
    ONE_WAY_TO_OVERWORLD("mcbi.portals.arrow.to_overworld", "mcbi.portals.one_way"),
    NOT_KNOWN_TO_NETHER("mcbi.portals.arrow.to_nether", "mcbi.portals.not_known"),
    NOT_KNOWN_TO_OVERWORLD("mcbi.portals.arrow.to_overworld", "mcbi.portals.not_known");

    private final String arrowKey;
    private final String wordsKey;

    Way(String arrowKey, String wordsKey) {
      this.arrowKey = arrowKey;
      this.wordsKey = wordsKey;
    }

    public String arrowKey() {
      return arrowKey;
    }

    public String wordsKey() {
      return wordsKey;
    }
  }
}
