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
    BOTH_WAYS("mcbi.portals.both_ways"),
    ONE_WAY_TO_NETHER("mcbi.portals.one_way.to_nether"),
    ONE_WAY_TO_OVERWORLD("mcbi.portals.one_way.to_overworld"),
    NOT_KNOWN_TO_NETHER("mcbi.portals.not_known.to_nether"),
    NOT_KNOWN_TO_OVERWORLD("mcbi.portals.not_known.to_overworld");

    private final String langKey;

    Way(String langKey) {
      this.langKey = langKey;
    }

    public String langKey() {
      return langKey;
    }
  }
}
