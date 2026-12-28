package ai.mcbi.portals;

import ai.mcbi.answers.ChatText;
import ai.mcbi.journal.Place;
import java.util.List;
import java.util.Optional;

// One link of the Portals tab, or a portal with a picture and no trip. details is the text under
// it, and advice how to give it a link of its own. name is that of the place it stands in.
public record PortalRow(
    Side overworld,
    Side nether,
    Way way,
    Optional<WayBack> wayBack,
    Star star,
    Optional<String> name,
    Optional<ChatText> details,
    Optional<ChatText> advice) {
  // portal is empty where none is connected yet. shared names the rows that use the same portal.
  public record Side(Optional<Place> portal, Optional<ChatText> shared) {}

  // Where the player arrives coming back through the portal a one-way link leads to.
  public record WayBack(Place arrival, ChatText text) {}

  // place is the portal a new star is for, and starred the portals whose stars the row shows.
  public record Star(Place place, List<Place> starred) {
    public Star {
      starred = List.copyOf(starred);
    }

    public boolean isOn() {
      return !starred.isEmpty();
    }
  }

  // How the two portals link. An arrow points the way the player travelled.
  public enum Way {
    BOTH_WAYS("mcbi.portals.arrow.both", "mcbi.portals.both_ways"),
    ONE_WAY_TO_NETHER("mcbi.portals.arrow.to_nether", "mcbi.portals.one_way"),
    ONE_WAY_TO_OVERWORLD("mcbi.portals.arrow.to_overworld", "mcbi.portals.one_way"),
    BACK_TO_NETHER("mcbi.portals.arrow.to_nether", "mcbi.portals.way_back"),
    BACK_TO_OVERWORLD("mcbi.portals.arrow.to_overworld", "mcbi.portals.way_back"),
    NOT_CONNECTED_TO_NETHER("mcbi.portals.arrow.to_nether", "mcbi.portals.not_connected"),
    NOT_CONNECTED_TO_OVERWORLD("mcbi.portals.arrow.to_overworld", "mcbi.portals.not_connected"),
    // No trip went through the portal.
    NOT_CONNECTED("", "mcbi.portals.not_connected");

    private final String arrowKey;
    private final String wordsKey;

    Way(String arrowKey, String wordsKey) {
      this.arrowKey = arrowKey;
      this.wordsKey = wordsKey;
    }

    public Optional<String> arrowKey() {
      return arrowKey.isEmpty() ? Optional.empty() : Optional.of(arrowKey);
    }

    public String wordsKey() {
      return wordsKey;
    }

    // The way back of a one-way link.
    public Way back() {
      return this == ONE_WAY_TO_NETHER ? BACK_TO_OVERWORLD : BACK_TO_NETHER;
    }
  }
}
