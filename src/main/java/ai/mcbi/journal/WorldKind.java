package ai.mcbi.journal;

import java.util.Arrays;
import java.util.Optional;

public enum WorldKind {
  SINGLE_PLAYER("single_player"),
  SERVER("server"),
  REALM("realm");

  private final String journalName;

  WorldKind(String journalName) {
    this.journalName = journalName;
  }

  public static Optional<WorldKind> fromJournalName(String name) {
    return Arrays.stream(values()).filter(kind -> kind.journalName.equals(name)).findFirst();
  }

  public String journalName() {
    return journalName;
  }
}
